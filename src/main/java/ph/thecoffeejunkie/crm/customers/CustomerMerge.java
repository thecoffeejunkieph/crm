package ph.thecoffeejunkie.crm.customers;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditChanges;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.identity.Users;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.Scope;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Moves everything of a duplicate customer to the one that is kept, in one transaction and without undo (spec
 * 2026-12-15). Plain SQL across tables, so customers need not depend on the sales, deals and leads modules.
 */
@Service
class CustomerMerge {

    private static final String ENTITY = "CUSTOMER";

    /** Every foreign key to customer, as "table.column". */
    static final Set<String> HANDLED = Set.of("sales_order.customer_id", "customer_contact.customer_id",
            "customer_address.customer_id", "deal.customer_id", "follow_up.customer_id", "lead.customer_id",
            "customer.merged_into_id");

    private final Customers customers;
    private final CustomerRepository repo;
    private final CustomerContactRepository contacts;
    private final Users users;
    private final AuditLog audit;
    private final ApplicationEventPublisher events;
    private final JdbcTemplate jdbc;

    CustomerMerge(Customers customers, CustomerRepository repo, CustomerContactRepository contacts, Users users,
                  AuditLog audit, ApplicationEventPublisher events, JdbcTemplate jdbc) {
        this.customers = customers;
        this.repo = repo;
        this.contacts = contacts;
        this.users = users;
        this.audit = audit;
        this.events = events;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    CustomerMergePreview preview(Scope s, long keptId, long duplicateId) {
        requireDifferent(keptId, duplicateId);
        Customer kept = customers.findVisible(keptId, s, true);
        Customer dup = customers.findVisible(duplicateId, s, true);
        requireActive(kept, dup);
        return new CustomerMergePreview(customers.toResponse(kept), customers.toResponse(dup), counts(duplicateId));
    }

    @Transactional
    CustomerResponse merge(Scope s, long keptId, CustomerMergeRequest req) {
        long dupId = req.duplicateId();
        Long repId = req.repId();
        requireDifferent(keptId, dupId);
        // Lock before loading, so the entities are current. This also holds back new rows that reference either one.
        jdbc.queryForList("select id from customer where id in (?, ?) order by id for update", Long.class, keptId, dupId);
        Customer kept = customers.findVisible(keptId, s, true);
        Customer dup = customers.findVisible(dupId, s, true);
        requireActive(kept, dup);
        Customers.requireVersion(kept.version, req.version());
        Customers.requireVersion(dup.version, req.duplicateVersion());
        if (repId != null && !users.isActiveWithRole(repId, Role.SALES)) {
            throw Customers.invalid("repId", "Choose an active sales user.");
        }

        CustomerMergeCounts counts = counts(dupId);
        handOverOpenWork(kept, dup, repId);
        List<Long> signedOut = jdbc.queryForList("select id from customer_contact where customer_id = ? "
                + "and archived_at is null", Long.class, dupId);
        moveRows(keptId, dupId);

        AuditChanges changes = AuditChanges.diff().field("assignedRepId", kept.assignedRepId, repId);
        kept.assignedRepId = repId;
        fillBlanks(kept, dup);
        takeEmail(kept, dup);
        Instant now = Instant.now();
        kept.updatedAt = now;
        dup.updatedAt = now;
        dup.archivedAt = now;
        dup.mergedIntoId = keptId;
        repo.saveAndFlush(kept);
        repo.saveAndFlush(dup);

        String summary = "Merged " + dup.displayName + " into " + kept.displayName + " (orders: " + counts.orders()
                + ", contacts: " + counts.contacts() + ", addresses: " + counts.addresses() + ", deals: " + counts.deals()
                + ", follow-ups: " + counts.followUps() + ", leads: " + counts.leads() + ", files: " + counts.files() + ")";
        audit.record(AuditAction.CUSTOMER_MERGED, ENTITY, keptId, summary, changes);
        audit.record(AuditAction.CUSTOMER_MERGED, ENTITY, dupId, summary, null);
        signedOut.forEach(customers::revokeAfterCommit); // their sessions carry the duplicate's id
        return customers.toResponse(kept);
    }

    private static void requireDifferent(long keptId, long dupId) {
        if (keptId == dupId) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Choose two different customers.");
        }
    }

    private static void requireActive(Customer... both) {
        for (Customer c : both) {
            if (c.archivedAt != null) {
                throw new DomainException(ErrorCode.INVALID_STATE, c.displayName + " is archived.");
            }
        }
    }

    private CustomerMergeCounts counts(long id) {
        return jdbc.queryForObject("select (select count(*) from sales_order where customer_id = c.id), "
                + "(select count(*) from customer_contact where customer_id = c.id and archived_at is null), "
                + "(select count(*) from customer_address where customer_id = c.id and archived_at is null), "
                + "(select count(*) from deal where customer_id = c.id), "
                + "(select count(*) from follow_up where customer_id = c.id), "
                + "(select count(*) from lead where customer_id = c.id), "
                + "(select count(*) from attachment where subject_type = 'CUSTOMER' and subject_id = c.id "
                + "and archived_at is null) from customer c where c.id = ?",
                (rs, i) -> new CustomerMergeCounts(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4),
                        rs.getLong(5), rs.getLong(6), rs.getLong(7)), id);
    }

    /** Before the rows move, while each customer's open work can still be told apart. Listeners flush what they change. */
    private void handOverOpenWork(Customer kept, Customer dup, Long repId) {
        if (repId == null) {
            return; // nobody to hand it to: owners stay
        }
        events.publishEvent(new CustomerReassigned(dup.id, dup.assignedRepId, repId));
        if (!Objects.equals(kept.assignedRepId, repId)) {
            events.publishEvent(new CustomerReassigned(kept.id, kept.assignedRepId, repId));
            if (kept.assignedRepId != null) {
                // The duplicate's follow-ups held by the kept customer's previous rep, who loses access too.
                events.publishEvent(new CustomerReassigned(dup.id, kept.assignedRepId, repId));
            }
        }
    }

    /** Versions go up, so someone who had a moved row open gets STALE_VERSION instead of saving it back. */
    private void moveRows(long keptId, long dupId) {
        List<Long> orders = jdbc.queryForList("update sales_order set customer_id = ?, version = version + 1, "
                + "updated_at = now() where customer_id = ? returning id", Long.class, keptId, dupId);
        for (String table : List.of("customer_contact", "deal", "follow_up", "lead")) {
            jdbc.update("update " + table + " set customer_id = ?, version = version + 1, updated_at = now() "
                    + "where customer_id = ?", keptId, dupId);
        }
        // The kept customer's default wins; one statement, so the one-default index never sees two.
        jdbc.update("update customer_address set customer_id = ?, version = version + 1, updated_at = now(), "
                + "is_default = is_default and not exists (select 1 from customer_address k where k.customer_id = ? "
                + "and k.is_default and k.archived_at is null) where customer_id = ?", keptId, keptId, dupId);
        jdbc.update("update attachment set subject_id = ? where subject_type = 'CUSTOMER' and subject_id = ?",
                keptId, dupId);
        jdbc.update("update customer set merged_into_id = ?, version = version + 1, updated_at = now() "
                + "where merged_into_id = ?", keptId, dupId);
        // An approval is tied to the order's customer, so a pending one can no longer be used.
        Object ids = orders.toArray(Long[]::new);
        jdbc.update("update approval_request set status = 'CANCELLED', version = version + 1 where status = 'PENDING' "
                + "and (subject_type in ('ORDER', 'ORDER_RELEASE') and subject_id = any(?) or subject_type = 'INVOICE' "
                + "and subject_id in (select id from invoice where order_id = any(?)))", ids, ids);
    }

    /** Type, payment terms, tax treatment and credit limit stay: a blank limit means a cash customer. */
    private static void fillBlanks(Customer kept, Customer dup) {
        kept.businessName = first(kept.businessName, dup.businessName);
        kept.tin = first(kept.tin, dup.tin);
        kept.address = first(kept.address, dup.address);
        kept.phone = first(kept.phone, dup.phone);
        kept.socialMedia = first(kept.socialMedia, dup.socialMedia);
        kept.sourceId = first(kept.sourceId, dup.sourceId);
        kept.shippingMethodId = first(kept.shippingMethodId, dup.shippingMethodId);
        kept.convertedFromLeadId = first(kept.convertedFromLeadId, dup.convertedFromLeadId);
        if (!blank(dup.notes)) {
            kept.notes = (blank(kept.notes) ? "" : kept.notes + "\n\n") + "Merged from " + dup.displayName + ":\n"
                    + dup.notes;
        }
    }

    /** After the contacts moved. A second real email becomes a contact, so the duplicate check still finds it. */
    private void takeEmail(Customer kept, Customer dup) {
        if (blank(dup.email) || CustomerEmails.isPlaceholder(dup.email)) {
            return;
        }
        String email = CustomerEmails.normalise(dup.email);
        if (blank(kept.email) || CustomerEmails.isPlaceholder(kept.email)) {
            kept.email = email;
        } else if (!email.equals(CustomerEmails.normalise(kept.email)) && !onActiveContact(email)) {
            CustomerContact k = new CustomerContact();
            k.customerId = kept.id;
            k.name = dup.displayName;
            k.email = email;
            k.receivesInvoices = false;
            contacts.saveAndFlush(k);
        }
    }

    private boolean onActiveContact(String email) {
        return jdbc.queryForObject("select exists (select 1 from customer_contact where archived_at is null "
                + "and lower(email) = ?)", Boolean.class, email);
    }

    private static boolean blank(Object value) {
        return value == null || value instanceof String s && s.isBlank();
    }

    private static <T> T first(T kept, T duplicate) {
        return blank(kept) ? duplicate : kept;
    }
}
