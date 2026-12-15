package ph.thecoffeejunkie.crm.sales;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.identity.SessionAdmin;
import ph.thecoffeejunkie.crm.shared.Role;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.as;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.line;

/** Merging a duplicate customer into the one to keep (spec 2026-12-15, section 4). */
@IntegrationTest
class CustomerMergeIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean SessionAdmin sessions;
    @Value("${spring.datasource.url}") String url;

    SalesFixture f;
    RequestPostProcessor admin;
    long adminId;
    long repA;
    long repB;
    long product;
    /** Handled by repA. */
    long kept;
    /** Handled by repB. */
    long dup;

    @BeforeEach
    void seed() {
        f = new SalesFixture(jdbc, mvc);
        adminId = f.user("adm", Role.ADMIN);
        admin = as(adminId, Role.ADMIN);
        repA = f.user("a", Role.SALES);
        repB = f.user("b", Role.SALES);
        product = f.product("P", "10.00", null, "VATABLE");
        kept = f.customer("kept", repA);
        dup = f.customer("dup", repB);
    }

    @AfterEach
    void cleanUp() {
        Mockito.reset(sessions);
        String mine = "(select id from customer where display_name like '" + f.tag + "%')";
        jdbc.update("update customer set merged_into_id = null, converted_from_lead_id = null where id in " + mine);
        jdbc.update("delete from deal where customer_id in " + mine);
        jdbc.update("delete from follow_up where customer_id in " + mine);
        jdbc.update("delete from lead where created_by = ?", adminId);
        jdbc.update("delete from attachment where uploaded_by = ?", adminId);
        f.cleanUp();
    }

    // --- seeding ---

    private long order(long customerId) throws Exception {
        return f.createdOrder(admin, customerId, line(product, "1"));
    }

    private long address(long customerId, String label, boolean isDefault, boolean archived) {
        return jdbc.queryForObject("insert into customer_address (customer_id, label, address, is_default, archived_at) "
                + "values (?, ?, 'Somewhere', ?, case when ? then now() end) returning id", Long.class, customerId, label,
                isDefault, archived);
    }

    private long deal(long customerId, long repId, String stage) {
        return jdbc.queryForObject("insert into deal (customer_id, rep_id, title, stage, created_by) "
                + "values (?, ?, 'Beans', ?, ?) returning id", Long.class, customerId, repId, stage, adminId);
    }

    private long followUp(long customerId, long assigneeId, boolean done) {
        return jdbc.queryForObject("insert into follow_up (customer_id, assignee_id, title, due_date, created_by, done_at) "
                + "values (?, ?, 'Call', current_date, ?, case when ? then now() end) returning id", Long.class,
                customerId, assigneeId, adminId, done);
    }

    private long lead(long customerId) {
        return jdbc.queryForObject("insert into lead (contact_name, phone, customer_id, created_by) "
                + "values ('Lee', '1', ?, ?) returning id", Long.class, customerId, adminId);
    }

    private long file(String subjectType, long subjectId, boolean archived) {
        return jdbc.queryForObject("insert into attachment (subject_type, subject_id, object_key, file_name, content_type, "
                + "size_bytes, uploaded_by, archived_at) values (?, ?, gen_random_uuid()::text, 'a.pdf', 'application/pdf', "
                + "1, ?, case when ? then now() end) returning id", Long.class, subjectType, subjectId, adminId, archived);
    }

    private long archivedContact(long customerId, String name) {
        long id = f.contact(customerId, name, true);
        jdbc.update("update customer_contact set archived_at = now() where id = ?", id);
        return id;
    }

    private long invoice(long orderId) {
        return jdbc.queryForObject("insert into invoice (number, order_id, order_revision, status, issued_at, due_date, "
                + "customer_snapshot, lines_snapshot, vatable_sales, vat, vat_exempt_sales, zero_rated_sales, "
                + "shipping_fee, total, issued_by) values (?, ?, 0, 'ISSUED', now(), current_date, '{}', '[]', 0, 0, 0, "
                + "0, 0, 0, ?) returning id", Long.class, "SI-" + f.tag, orderId, adminId);
    }

    private long approval(String type, String subjectType, long subjectId, String status) {
        return jdbc.queryForObject("insert into approval_request (type, subject_type, subject_id, subject_version, "
                + "requested_value, reason, status, requested_by) values (?, ?, ?, 1, '{}', 'please', ?, ?) returning id",
                Long.class, type, subjectType, subjectId, status, repB);
    }

    private void set(long customerId, String column, Object value) {
        jdbc.update("update customer set " + column + " = ? where id = ?", value, customerId);
    }

    // --- calls and reads ---

    private long version(long customerId) {
        return jdbc.queryForObject("select version from customer where id = ?", Long.class, customerId);
    }

    private ResultActions merge(long keptId, long dupId, Long repId, long version, long dupVersion) throws Exception {
        return mvc.perform(f.json(post("/api/customers/" + keptId + "/merge"), "{\"duplicateId\":" + dupId
                + ",\"repId\":" + repId + ",\"version\":" + version + ",\"duplicateVersion\":" + dupVersion + "}")
                .with(admin));
    }

    private ResultActions merge(long keptId, long dupId, Long repId) throws Exception {
        return merge(keptId, dupId, repId, version(keptId), version(dupId));
    }

    private void merged() throws Exception {
        merge(kept, dup, repA).andExpect(status().isOk());
    }

    private ResultActions preview(long keptId, long dupId) throws Exception {
        return mvc.perform(get("/api/customers/" + keptId + "/merge-preview").param("duplicateId", "" + dupId)
                .with(admin));
    }

    private ResultActions customer(long id) throws Exception {
        return mvc.perform(get("/api/customers/" + id).with(admin)).andExpect(status().isOk());
    }

    private Long number(String table, String column, long id) {
        return jdbc.queryForObject("select " + column + " from " + table + " where id = ?", Long.class, id);
    }

    private long owner(String table, long id) {
        return number(table, "customer_id", id);
    }

    private Map<String, Object> row(long customerId) {
        return jdbc.queryForMap("select * from customer where id = ?", customerId);
    }

    private String approvalStatus(long approvalId) {
        return jdbc.queryForObject("select status from approval_request where id = ?", String.class, approvalId);
    }

    private List<String> emails(long customerId) {
        return jdbc.queryForList("select email from customer_contact where customer_id = ? order by id", String.class,
                customerId);
    }

    private String mail(String name) {
        return f.contactEmail(name);
    }

    // --- tests ---

    @Test
    void previewCounts() throws Exception {
        long order = order(dup);
        order(dup);
        order(kept);
        f.contact(dup, "c1", true);
        archivedContact(dup, "c2");
        address(dup, "Cafe", true, false);
        address(dup, "Office", false, false);
        address(dup, "Old", false, true);
        deal(dup, repB, "DISCOVERY");
        deal(dup, repB, "WON");
        deal(dup, repB, "PROPOSAL");
        followUp(dup, repB, false);
        followUp(dup, repB, true);
        lead(dup);
        file("CUSTOMER", dup, false);
        file("CUSTOMER", dup, false);
        file("CUSTOMER", dup, false);
        file("CUSTOMER", dup, true);
        file("ORDER", dup, false); // an order that happens to have the customer's id
        long before = version(dup);

        preview(kept, dup).andExpect(status().isOk())
                .andExpect(jsonPath("$.kept.id").value(kept)).andExpect(jsonPath("$.duplicate.id").value(dup))
                .andExpect(jsonPath("$.counts.orders").value(2)).andExpect(jsonPath("$.counts.contacts").value(1))
                .andExpect(jsonPath("$.counts.addresses").value(2)).andExpect(jsonPath("$.counts.deals").value(3))
                .andExpect(jsonPath("$.counts.followUps").value(2)).andExpect(jsonPath("$.counts.leads").value(1))
                .andExpect(jsonPath("$.counts.files").value(3));

        assertThat(version(dup)).isEqualTo(before);
        assertThat(row(dup).get("archived_at")).isNull();
        assertThat(owner("sales_order", order)).isEqualTo(dup);
    }

    @Test
    void movesEveryRecordType() throws Exception {
        long order = order(dup), contact = f.contact(dup, "c1", true), archived = archivedContact(dup, "c2");
        long address = address(dup, "Cafe", false, false), oldAddress = address(dup, "Old", false, true);
        long deal = deal(dup, repB, "WON"), followUp = followUp(dup, repB, true), lead = lead(dup);
        long file = file("CUSTOMER", dup, false), removedFile = file("CUSTOMER", dup, true);
        long otherFile = file("ORDER", dup, false);

        merged();

        assertThat(owner("sales_order", order)).isEqualTo(kept);
        assertThat(owner("customer_contact", contact)).isEqualTo(kept);
        assertThat(owner("customer_contact", archived)).isEqualTo(kept);
        assertThat(owner("customer_address", address)).isEqualTo(kept);
        assertThat(owner("customer_address", oldAddress)).isEqualTo(kept);
        assertThat(owner("deal", deal)).isEqualTo(kept);
        assertThat(owner("follow_up", followUp)).isEqualTo(kept);
        assertThat(owner("lead", lead)).isEqualTo(kept);
        assertThat(number("attachment", "subject_id", file)).isEqualTo(kept);
        assertThat(number("attachment", "subject_id", removedFile)).isEqualTo(kept);
        assertThat(number("attachment", "subject_id", otherFile)).isEqualTo(dup);
        // Every moved row is stale to anyone who had it open.
        for (var moved : Map.of("customer_contact", contact, "customer_address", address, "deal", deal,
                "follow_up", followUp, "lead", lead).entrySet()) {
            assertThat(number(moved.getKey(), "version", moved.getValue())).as(moved.getKey()).isEqualTo(1);
        }
    }

    @Test
    void orderKeepsItsSalesCredit() throws Exception {
        long order = order(dup);
        jdbc.update("update sales_order set rep_id = ? where id = ?", repB, order);
        merged();
        assertThat(owner("sales_order", order)).isEqualTo(kept);
        assertThat(number("sales_order", "rep_id", order)).isEqualTo(repB);
    }

    @Test
    void keptRepSeesOrdersOtherRepDoesNot() throws Exception {
        long order = order(dup);
        mvc.perform(get("/api/orders/" + order).with(as(repB, Role.SALES))).andExpect(status().isOk());
        mvc.perform(get("/api/orders/" + order).with(as(repA, Role.SALES))).andExpect(status().isNotFound());
        merged();
        mvc.perform(get("/api/orders/" + order).with(as(repA, Role.SALES))).andExpect(status().isOk());
        mvc.perform(get("/api/orders/" + order).with(as(repB, Role.SALES))).andExpect(status().isNotFound());
    }

    @Test
    void openWorkGoesToChosenRep() throws Exception {
        long repC = f.user("c", Role.SALES);
        long open = deal(dup, repB, "PROPOSAL"), won = deal(dup, repB, "WON"), keptDeal = deal(kept, repA, "DISCOVERY");
        long todo = followUp(dup, repB, false), done = followUp(dup, repB, true);
        long todoOfKeptRep = followUp(dup, repA, false), keptTodo = followUp(kept, repA, false);

        merge(kept, dup, repC).andExpect(status().isOk()).andExpect(jsonPath("$.assignedRepId").value(repC));

        assertThat(number("deal", "rep_id", open)).isEqualTo(repC);
        assertThat(number("deal", "rep_id", won)).isEqualTo(repB);
        assertThat(number("deal", "rep_id", keptDeal)).isEqualTo(repC);
        assertThat(number("follow_up", "assignee_id", todo)).isEqualTo(repC);
        assertThat(number("follow_up", "assignee_id", done)).isEqualTo(repB);
        assertThat(number("follow_up", "assignee_id", todoOfKeptRep)).isEqualTo(repC);
        assertThat(number("follow_up", "assignee_id", keptTodo)).isEqualTo(repC);
        assertThat(owner("deal", open)).isEqualTo(kept);
        assertThat(owner("follow_up", todo)).isEqualTo(kept);
    }

    @Test
    void noRepLeavesOpenWorkWithItsOwner() throws Exception {
        long open = deal(dup, repB, "PROPOSAL"), todo = followUp(dup, repB, false);
        merge(kept, dup, null).andExpect(status().isOk()).andExpect(jsonPath("$.assignedRepId").doesNotExist());
        assertThat(number("deal", "rep_id", open)).isEqualTo(repB);
        assertThat(number("follow_up", "assignee_id", todo)).isEqualTo(repB);
    }

    @Test
    void choosingTheDuplicatesRep() throws Exception {
        long keptDeal = deal(kept, repA, "DISCOVERY"), keptTodo = followUp(kept, repA, false);
        long dupDeal = deal(dup, repB, "DISCOVERY");
        merge(kept, dup, repB).andExpect(status().isOk()).andExpect(jsonPath("$.assignedRepId").value(repB));
        assertThat(number("deal", "rep_id", keptDeal)).isEqualTo(repB);
        assertThat(number("follow_up", "assignee_id", keptTodo)).isEqualTo(repB);
        assertThat(number("deal", "rep_id", dupDeal)).isEqualTo(repB);
    }

    @Test
    void fillsBlanksOnly() throws Exception {
        long lead = lead(dup);
        set(kept, "tin", " ");
        set(kept, "address", "Kept street");
        set(dup, "tin", "999-888-777");
        set(dup, "address", "Dup street");
        set(dup, "phone", "0917");
        set(dup, "business_name", "Dup Inc");
        set(dup, "social_media", "@dup");
        set(dup, "source_id", 1L);
        set(dup, "shipping_method_id", 1L);
        set(dup, "converted_from_lead_id", lead);

        merged();

        assertThat(row(kept)).containsEntry("tin", "999-888-777").containsEntry("phone", "0917")
                .containsEntry("business_name", "Dup Inc").containsEntry("social_media", "@dup")
                .containsEntry("source_id", 1L).containsEntry("shipping_method_id", 1L)
                .containsEntry("converted_from_lead_id", lead).containsEntry("address", "Kept street");
    }

    @Test
    void neverTouchesTermsOrCreditLimit() throws Exception {
        set(dup, "credit_limit", 5000);
        set(dup, "type", "INDIVIDUAL");
        set(dup, "payment_term_id", 1L);
        set(dup, "tax_treatment", "ZERO_RATED");
        merged();
        assertThat(row(kept)).containsEntry("credit_limit", null).containsEntry("type", "BUSINESS")
                .containsEntry("payment_term_id", 3L).containsEntry("tax_treatment", "REGULAR");
    }

    @Test
    void joinsNotes() throws Exception {
        set(kept, "notes", "Likes dark roast");
        set(dup, "notes", "Pays cash");
        merged();
        String joined = "Likes dark roast\n\nMerged from " + f.tag + "dup:\nPays cash";
        assertThat(row(kept)).containsEntry("notes", joined);

        long noNotes = f.customer("nonotes", repB);
        merge(kept, noNotes, repA).andExpect(status().isOk());
        assertThat(row(kept)).containsEntry("notes", joined);

        long blank = f.customer("blank", repA), noted = f.customer("noted", repB);
        set(noted, "notes", "Pays cash");
        merge(blank, noted, repA).andExpect(status().isOk());
        assertThat(row(blank)).containsEntry("notes", "Merged from " + f.tag + "noted:\nPays cash");
    }

    @Test
    void placeholderTakesDuplicatesRealEmail() throws Exception {
        set(kept, "email", "customer-" + kept + "@placeholder.invalid");
        set(dup, "email", mail("real"));
        merge(kept, dup, repA).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(mail("real")))
                .andExpect(jsonPath("$.contacts", hasSize(0)));

        // and a duplicate's placeholder is never carried over
        long other = f.customer("other", repB);
        set(other, "email", "customer-" + other + "@placeholder.invalid");
        merge(kept, other, repA).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(mail("real")))
                .andExpect(jsonPath("$.contacts", hasSize(0)));
    }

    @Test
    void differentRealEmailBecomesAContact() throws Exception {
        set(kept, "email", mail("kept"));
        set(dup, "email", mail("dup"));
        merge(kept, dup, repA).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(mail("kept")))
                .andExpect(jsonPath("$.contacts", hasSize(1)))
                .andExpect(jsonPath("$.contacts[0].name").value(f.tag + "dup"))
                .andExpect(jsonPath("$.contacts[0].email").value(mail("dup")))
                .andExpect(jsonPath("$.contacts[0].portalEnabled").value(false))
                .andExpect(jsonPath("$.contacts[0].receivesInvoices").value(false));

        mvc.perform(f.json(post("/api/customers"), "{\"type\":\"BUSINESS\",\"displayName\":\"" + f.tag
                        + "again\",\"email\":\"" + mail("dup") + "\",\"paymentTermId\":3}").with(admin))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.errors[0].message").value(containsString(f.tag + "kept")));
    }

    @Test
    void emailAlreadyOnAContactAddsNone() throws Exception {
        set(kept, "email", mail("kept"));
        f.contact(dup, "boss", true);
        set(dup, "email", mail("boss").toUpperCase());
        merged();
        assertThat(emails(kept)).containsExactly(mail("boss"));
    }

    @Test
    void keptDefaultAddressWins() throws Exception {
        long mine = address(kept, "Mine", true, false), theirs = address(dup, "Theirs", true, false);
        merged();
        assertThat(defaults(kept)).containsExactly(mine);
        assertThat(owner("customer_address", theirs)).isEqualTo(kept);

        long noDefault = f.customer("nodefault", repA), other = f.customer("other", repB);
        long used = address(other, "Used", true, false);
        merge(noDefault, other, repA).andExpect(status().isOk());
        assertThat(defaults(noDefault)).containsExactly(used);
    }

    private List<Long> defaults(long customerId) {
        return jdbc.queryForList("select id from customer_address where customer_id = ? and is_default", Long.class,
                customerId);
    }

    @Test
    void staleOrderSaveIsRefused() throws Exception {
        long order = order(dup), before = f.version(order);
        merged();
        mvc.perform(f.json(put("/api/orders/" + order), "{\"customerId\":" + dup + ",\"version\":" + before
                        + ",\"lines\":[" + line(product, "2") + "]}").with(admin))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
        assertThat(owner("sales_order", order)).isEqualTo(kept);
    }

    @Test
    void pendingApprovalsAreCancelled() throws Exception {
        long order = order(dup), own = order(kept), invoice = invoice(order);
        long discount = approval("DISCOUNT", "ORDER", order, "PENDING");
        long release = approval("CREDIT_LIMIT", "ORDER_RELEASE", order, "PENDING");
        long voiding = approval("INVOICE_VOID", "INVOICE", invoice, "PENDING");
        long decided = approval("BELOW_COST", "ORDER", order, "APPROVED");
        long untouched = approval("DISCOUNT", "ORDER", own, "PENDING");
        merged();
        assertThat(List.of(approvalStatus(discount), approvalStatus(release), approvalStatus(voiding))).containsOnly("CANCELLED");
        assertThat(number("approval_request", "version", discount)).isEqualTo(1);
        assertThat(approvalStatus(decided)).isEqualTo("APPROVED");
        assertThat(approvalStatus(untouched)).isEqualTo("PENDING");
    }

    @Test
    void movedPortalContactIsSignedOut() throws Exception {
        long moved = f.contact(dup, "moved", true), stays = f.contact(kept, "stays", true);
        merged();
        verify(sessions).revokeAll("contact:" + moved);
        verify(sessions, never()).revokeAll("contact:" + stays);
    }

    @Test
    void duplicateIsArchivedAndLinked() throws Exception {
        order(dup);
        merged();
        customer(dup).andExpect(jsonPath("$.archivedAt").isNotEmpty())
                .andExpect(jsonPath("$.mergedIntoId").value(kept))
                .andExpect(jsonPath("$.mergedIntoName").value(f.tag + "kept"));
        customer(kept).andExpect(jsonPath("$.archivedAt").doesNotExist())
                .andExpect(jsonPath("$.mergedIntoId").doesNotExist());
        for (long id : new long[] {kept, dup}) {
            String history = SalesFixture.body(mvc.perform(get("/api/customers/" + id + "/history").with(admin)));
            List<String> summaries = JsonPath.read(history, "$.content[?(@.action=='CUSTOMER_MERGED')].summary");
            assertThat(summaries).singleElement().asString().contains(f.tag + "kept", f.tag + "dup", "orders: 1");
        }
    }

    @Test
    void chainedMergeRelinks() throws Exception {
        long last = f.customer("last", repA);
        merged();
        merge(last, kept, repA).andExpect(status().isOk());
        assertThat(number("customer", "merged_into_id", dup)).isEqualTo(last);
        assertThat(number("customer", "merged_into_id", kept)).isEqualTo(last);
    }

    @Test
    void secondIdenticalMergeRefused() throws Exception {
        order(dup);
        f.contact(dup, "c", true);
        set(dup, "notes", "Once");
        merged();
        Map<String, Object> before = row(kept);
        merge(kept, dup, repA).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        assertThat(row(kept)).isEqualTo(before);
        assertThat(emails(kept)).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from sales_order where customer_id = ?", Integer.class, kept))
                .isEqualTo(1);
    }

    @Test
    void refusals() throws Exception {
        long order = order(dup);
        merge(kept, kept, repA).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        long gone = f.customer("gone", repA);
        set(gone, "archived_at", new java.sql.Timestamp(0));
        merge(gone, dup, repA).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        merge(kept, gone, repA).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        merge(kept, dup, adminId).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("repId"));
        merge(kept, dup, repA, version(kept) + 1, version(dup)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
        merge(kept, dup, repA, version(kept), version(dup) + 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
        merge(kept, 999_999_999L, repA, 0, 0).andExpect(status().isNotFound());
        merge(999_999_999L, dup, repA, 0, 0).andExpect(status().isNotFound());
        preview(kept, 999_999_999L).andExpect(status().isNotFound());
        assertThat(owner("sales_order", order)).isEqualTo(dup);
    }

    @Test
    void failureMovesNothing() throws Exception {
        long order = order(dup), lead = lead(dup), deal = deal(dup, repB, "DISCOVERY");
        // The app's own role may not create triggers.
        var owner = new JdbcTemplate(new DriverManagerDataSource(url, "crm_owner", "crm_owner"));
        owner.execute("create function merge_boom() returns trigger language plpgsql as "
                + "$$ begin raise exception 'boom'; end $$");
        try {
            owner.execute("create trigger merge_boom before update on lead for each row when (old.id = " + lead
                    + ") execute function merge_boom()");
            merge(kept, dup, repA).andExpect(status().is5xxServerError());
        } finally {
            owner.execute("drop function merge_boom() cascade");
        }
        assertThat(owner("sales_order", order)).isEqualTo(dup);
        assertThat(number("deal", "rep_id", deal)).isEqualTo(repB);
        assertThat(row(dup).get("archived_at")).isNull();
        verify(sessions, never()).revokeAll(anyString());
    }
}
