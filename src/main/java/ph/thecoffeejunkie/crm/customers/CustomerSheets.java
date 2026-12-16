package ph.thecoffeejunkie.crm.customers;

import jakarta.validation.Validator;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.identity.Users;
import ph.thecoffeejunkie.crm.settings.PaymentTermResponse;
import ph.thecoffeejunkie.crm.settings.PaymentTerms;
import ph.thecoffeejunkie.crm.settings.ShippingMethods;
import ph.thecoffeejunkie.crm.shared.Scope;
import ph.thecoffeejunkie.crm.shared.Sheets;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static ph.thecoffeejunkie.crm.shared.Sheets.decimal;
import static ph.thecoffeejunkie.crm.shared.Sheets.enumOf;

/** Customer CSV import and CSV/XLSX export (F-110). Import columns are the export's; extra columns are ignored. */
@Service
class CustomerSheets {

    static final List<String> COLUMNS = List.of("type", "displayName", "businessName", "tin", "address", "phone",
            "email", "creditLimit", "paymentTerms", "taxTreatment", "notes", "socialMedia",
            "preferredShipping");

    private final Customers customers;
    private final CustomerRepository repo;
    private final CustomerEmails emails;
    private final Users users;
    private final AuditLog audit;
    private final Validator validator;
    private final PaymentTerms paymentTerms;
    private final ShippingMethods shippingMethods;

    CustomerSheets(Customers customers, CustomerRepository repo, CustomerEmails emails, Users users, AuditLog audit,
                   Validator validator, PaymentTerms paymentTerms, ShippingMethods shippingMethods) {
        this.paymentTerms = paymentTerms;
        this.shippingMethods = shippingMethods;
        this.customers = customers;
        this.repo = repo;
        this.emails = emails;
        this.users = users;
        this.audit = audit;
        this.validator = validator;
    }

    /** Active customers the caller can see. */
    @Transactional
    ResponseEntity<byte[]> export(Scope s, String format) {
        // ponytail: loads every visible customer in memory; stream if the list grows past tens of thousands.
        List<Customer> all = repo.findAll(CustomerScopes.visibleTo(s), Sort.by("displayName"));
        var repIds = new HashSet<>(all.stream().map(c -> c.assignedRepId).filter(Objects::nonNull).toList());
        Map<Long, String> reps = repIds.isEmpty() ? Map.of() : users.displayNames(repIds);
        Map<Long, PaymentTermResponse> terms = paymentTerms.byIds(all.stream().map(c -> c.paymentTermId).toList());
        Map<Long, String> methods = shippingMethods.names(all.stream().map(c -> c.shippingMethodId).toList());
        List<List<?>> rows = all.stream().<List<?>>map(c -> java.util.Arrays.asList(c.id, c.type, c.displayName,
                c.businessName, c.tin, c.address, c.phone, CustomerEmails.isPlaceholder(c.email) ? null : c.email,
                c.creditLimit, terms.get(c.paymentTermId).name(),
                c.taxTreatment, c.notes, c.socialMedia,
                c.shippingMethodId == null ? null : methods.get(c.shippingMethodId),
                c.assignedRepId == null ? null : reps.get(c.assignedRepId))).toList();
        var header = new java.util.ArrayList<>(List.of("id"));
        header.addAll(COLUMNS);
        header.add("assignedRep");
        audit.record(AuditAction.EXPORTED, "CUSTOMER", null, "Exported " + rows.size() + " customers", null);
        return Sheets.export("customers", format, header, rows);
    }

    /** Creates new customers only; nothing is written on a dry run or when any row fails. */
    @Transactional
    Sheets.ImportResult importCsv(Scope s, byte[] file, boolean dryRun) {
        var seen = new HashSet<String>();
        return Sheets.importCsv(file, dryRun, validator, this::request,
                r -> !seen.add(CustomerEmails.normalise(r.email())) ? "This email is repeated in the file."
                        : emails.problem(r.email(), null).orElse(null),
                r -> customers.create(s, r));
    }

    /** Terms and shipping match active Settings list entries by name, any case; a blank term is left to the default. */
    CustomerRequest request(Map<String, String> r) {
        return new CustomerRequest(enumOf(CustomerType.class, "type", r.get("type")), r.get("displayname"),
                r.get("businessname"), r.get("tin"), r.get("address"), r.get("phone"), r.get("email"),
                decimal("creditLimit", r.get("creditlimit")), termId(r.get("paymentterms")), null, r.get("notes"),
                null, enumOf(TaxTreatment.class, "taxTreatment", r.get("taxtreatment")), r.get("socialmedia"),
                shippingId(r.get("preferredshipping")));
    }

    private Long termId(String name) {
        if (name == null) {
            return null;
        }
        long id = paymentTerms.idByName(name)
                .orElseThrow(() -> new IllegalArgumentException("Unknown payment terms: " + name));
        if (paymentTerms.get(id).archived()) {
            throw new IllegalArgumentException("Archived payment terms: " + name);
        }
        return id;
    }

    private Long shippingId(String name) {
        if (name == null) {
            return null;
        }
        long id = shippingMethods.idByName(name)
                .orElseThrow(() -> new IllegalArgumentException("Unknown shipping method: " + name));
        if (shippingMethods.get(id).archived()) {
            throw new IllegalArgumentException("Archived shipping method: " + name);
        }
        return id;
    }
}
