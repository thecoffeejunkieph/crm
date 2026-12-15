package ph.thecoffeejunkie.crm.settings;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** Customers, orders, invoices and the import sheet read terms and shipping from the Settings lists. */
@IntegrationTest
class SettingsListsSwitchIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CacheManager caches;
    @Value("${spring.datasource.url}") String url;

    final String tag = "SW" + UUID.randomUUID().toString().substring(0, 6);
    RequestPostProcessor admin;
    long product;

    @BeforeEach
    void seed() {
        long id = jdbc.queryForObject("with u as (insert into app_user (email, first_name, last_name) values (?, 'Adm', 'U') "
                + "returning id) insert into user_role select id, 'ADMIN' from u returning user_id", Long.class, tag + "adm@sw.it");
        admin = authentication(new UsernamePasswordAuthenticationToken(new StaffPrincipal(id, tag + "adm@sw.it", "Staff",
                Set.of(Role.ADMIN), Set.of()), null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        jdbc.update("insert into warehouse (code, name, is_default) select ?, 'Fixture', true "
                + "where not exists (select 1 from warehouse where is_default and archived_at is null)", tag + "WH");
        product = jdbc.queryForObject("insert into product (sku, name, unit, price, tax_class) "
                + "values (?, 'Beans', 'PC', 100.00, 'VATABLE') returning id", Long.class, tag + "P");
    }

    @AfterEach
    void cleanUp() {
        String customers = "select id from customer where display_name like '" + tag + "%'";
        String orders = "select id from sales_order where customer_id in (" + customers + ")";
        jdbc.update("delete from stock_reservation where sales_order_id in (" + orders + ")");
        jdbc.update("delete from invoice where order_id in (" + orders + ")");
        jdbc.update("delete from order_line where order_id in (" + orders + ")");
        jdbc.update("delete from sales_order where id in (" + orders + ")");
        jdbc.update("delete from customer where id in (" + customers + ")");
        jdbc.update("delete from product where sku like ?", tag + "%");
        jdbc.update("delete from warehouse where code = ?", tag + "WH");
        jdbc.update("delete from app_user where email like ?", tag + "%");
        jdbc.update("delete from payment_term where name like ?", tag + "%");
        jdbc.update("delete from shipping_method where name like ?", tag + "%");
        jdbc.update("update payment_term set name = 'Net 30', archived_at = null where id = 3");
        company("", "", "");
    }

    private void company(String name, String tin, String address) {
        jdbc.update("update app_setting set value = to_jsonb(?::text) where key = 'company.name'", name);
        jdbc.update("update app_setting set value = to_jsonb(?::text) where key = 'company.tin'", tin);
        jdbc.update("update app_setting set value = to_jsonb(?::text) where key = 'company.address'", address);
        caches.getCache("settings").clear();
    }

    private ResultActions send(MockHttpServletRequestBuilder b, String body) throws Exception {
        return mvc.perform(b.with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON).content(body).with(admin));
    }

    private ResultActions createCustomer(String name, String extra) throws Exception {
        return send(post("/api/customers"), "{\"type\":\"BUSINESS\",\"displayName\":\"" + tag + name + "\",\"email\":\""
                + tag.toLowerCase() + name + "@sls.ph\"" + extra + "}");
    }

    private static long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long archivedTerm(String name) {
        return jdbc.queryForObject("insert into payment_term (name, days, archived_at) values (?, 45, now()) returning id",
                Long.class, tag + name);
    }

    private String line() {
        return "{\"productId\":" + product + ",\"qty\":1}";
    }

    private long version(long orderId) {
        return jdbc.queryForObject("select version from sales_order where id = ?", Long.class, orderId);
    }

    @Test
    void customerCreatedWithoutTermGetsDefault() throws Exception {
        createCustomer("plain", "").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermId").value(1))
                .andExpect(jsonPath("$.paymentTermName").value("Due on Receipt"))
                .andExpect(jsonPath("$.paymentTermDays").value(0))
                .andExpect(jsonPath("$.shippingMethodId").doesNotExist());
        createCustomer("ships", ",\"paymentTermId\":2,\"shippingMethodId\":1").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermName").value("Net 15"))
                .andExpect(jsonPath("$.shippingMethodId").value(1))
                .andExpect(jsonPath("$.shippingMethodName").value("Lalamove"));
    }

    @Test
    void customerWithArchivedTermIsRefused() throws Exception {
        long term = archivedTerm("old");
        long method = jdbc.queryForObject("insert into shipping_method (name, archived_at) values (?, now()) returning id",
                Long.class, tag + "old");
        createCustomer("a", ",\"paymentTermId\":" + term).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_TERM_ARCHIVED"));
        createCustomer("b", ",\"shippingMethodId\":" + method).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SHIPPING_METHOD_ARCHIVED"));
    }

    @Test
    void orderTakesCustomersTermAndInvoiceDueFollowsDays() throws Exception {
        company("The Coffee Junkie Inc.", "123-456-789-000", "Makati City");
        long customer = id(createCustomer("net30", ",\"paymentTermId\":3").andExpect(status().isOk()));
        long order = id(send(post("/api/orders"), "{\"customerId\":" + customer + ",\"lines\":[" + line() + "]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentTermId").value(3))
                .andExpect(jsonPath("$.paymentTermName").value("Net 30"))
                .andExpect(jsonPath("$.paymentTermDays").value(30)));
        jdbc.update("update sales_order set status = 'CONFIRMED' where id = ?", order);
        String due = LocalDate.now(ZoneId.of("Asia/Manila")).plusDays(30).toString();
        mvc.perform(post("/api/orders/" + order + "/invoice").with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version(order) + "}")
                        .header("Idempotency-Key", UUID.randomUUID().toString()).with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dueDate").value(due));
        assertThat(jdbc.queryForObject("select customer_snapshot ->> 'paymentTerms' from invoice where order_id = ?",
                String.class, order)).isEqualTo("Net 30");
    }

    @Test
    void editKeepsArchivedTermWhenUnchanged() throws Exception {
        long customer = id(createCustomer("edit", "").andExpect(status().isOk()));
        long term = jdbc.queryForObject("insert into payment_term (name, days) values (?, 45) returning id", Long.class,
                tag + "kept");
        long order = id(send(post("/api/orders"), "{\"customerId\":" + customer + ",\"paymentTermId\":" + term
                + ",\"lines\":[" + line() + "]}").andExpect(status().isOk()));
        jdbc.update("update payment_term set archived_at = now() where id = ?", term);
        send(put("/api/orders/" + order), "{\"version\":" + version(order) + ",\"paymentTermId\":" + term
                + ",\"lines\":[" + line() + "]}").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermId").value(term));
        long other = archivedTerm("other");
        send(put("/api/orders/" + order), "{\"version\":" + version(order) + ",\"paymentTermId\":" + other
                + ",\"lines\":[" + line() + "]}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_TERM_ARCHIVED"));
    }

    @Test
    void renamedTermShowsNewNameOnOldRecords() throws Exception {
        long customer = id(createCustomer("renamed", ",\"paymentTermId\":3").andExpect(status().isOk()));
        jdbc.update("update payment_term set name = 'Thirty days' where id = 3");
        mvc.perform(get("/api/customers/" + customer).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermId").value(3))
                .andExpect(jsonPath("$.paymentTermName").value("Thirty days"));
    }

    @Test
    void importMatchesNamesIgnoringCase() throws Exception {
        String ok = "type,displayName,email,paymentTerms,preferredShipping\n"
                + "BUSINESS," + tag + "imp1," + mail("imp1") + ",net 30,lalamove\n"
                + "BUSINESS," + tag + "imp2," + mail("imp2") + ",,\n";
        importFile(ok).andExpect(status().isOk()).andExpect(jsonPath("$.created").value(2));
        assertThat(jdbc.queryForObject("select payment_term_id || '/' || shipping_method_id from customer "
                + "where display_name = ?", String.class, tag + "imp1")).isEqualTo("3/1");
        assertThat(jdbc.queryForObject("select payment_term_id || '/' || coalesce(shipping_method_id::text, '-') "
                + "from customer where display_name = ?", String.class, tag + "imp2")).isEqualTo("1/-");
        importFile("type,displayName,email,paymentTerms\nBUSINESS," + tag + "imp3," + mail("imp3") + ",Net 99\n").andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.errors[0].message", containsString("Net 99")));
        archivedTerm("gone");
        jdbc.update("insert into shipping_method (name, archived_at) values (?, now())", tag + "gone");
        for (String dryRun : new String[] {"true", "false"}) {
            importFile("type,displayName,email,paymentTerms\nBUSINESS," + tag + "imp4," + mail("imp4") + "," + tag + "GONE\n", dryRun)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(0))
                    .andExpect(jsonPath("$.errors[0].row").value(2))
                    .andExpect(jsonPath("$.errors[0].message").value("Archived payment terms: " + tag + "GONE"));
            importFile("type,displayName,email,preferredShipping\nBUSINESS," + tag + "imp5," + mail("imp5") + "," + tag + "gone\n", dryRun)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(0))
                    .andExpect(jsonPath("$.errors[0].message").value("Archived shipping method: " + tag + "gone"));
        }
    }

    /** V37 maps the old codes to the seeded rows. A scratch database, as in LeadSourceBackfillIT. */
    @Test
    void migrationMapsOldCodes() {
        String db = "switch_t";
        JdbcTemplate main = new JdbcTemplate(new DriverManagerDataSource(url, "crm_owner", "crm_owner"));
        main.execute("drop database if exists " + db + " with (force)");
        main.execute("create database " + db);
        try {
            var owner = new DriverManagerDataSource(url.replaceFirst("/crm$", "/" + db), "crm_owner", "crm_owner");
            Flyway.configure().dataSource(owner).locations("classpath:db/migration").target("36").load().migrate();
            JdbcTemplate old = new JdbcTemplate(owner);
            long user = old.queryForObject("insert into app_user (email, first_name, last_name) values ('m@x', 'M', 'U') "
                    + "returning id", Long.class);
            long wh = old.queryForObject("insert into warehouse (code, name) values ('M', 'M') returning id", Long.class);
            String[][] rows = {{"NET_60", "MORETA_SHIPPING_LINES"}, {"NET_15", "DROP_AND_GO"}, {"DUE_ON_RECEIPT", null},
                    {"NET_30", "SELF_PICKUP"}};
            for (int i = 0; i < rows.length; i++) {
                long c = old.queryForObject("insert into customer (type, display_name, payment_terms, preferred_shipping) "
                        + "values ('INDIVIDUAL', ?, ?, ?) returning id", Long.class, "C" + i, rows[i][0], rows[i][1]);
                long o = old.queryForObject("insert into sales_order (number, customer_id, status, payment_terms, "
                        + "created_by, ship_from_warehouse_id) values (?, ?, 'RELEASED', ?, ?, ?) returning id", Long.class,
                        "SO" + i, c, rows[i][0], user, wh);
                old.update("insert into delivery_order (number, sales_order_id, warehouse_id, method, status, customer_name, "
                        + "order_number, rep_user_id, shipping_method) values (?, ?, ?, 'DELIVERY', 'PICKING', 'C', ?, ?, ?)",
                        "DO" + i, o, wh, "SO" + i, user, rows[i][1]);
            }

            Flyway.configure().dataSource(owner).locations("classpath:db/migration").load().migrate();

            assertThat(old.queryForList("select c.payment_term_id || '/' || coalesce(c.shipping_method_id::text, '-') || '/' "
                    + "|| o.payment_term_id || '/' || coalesce(d.shipping_method_id::text, '-') from customer c "
                    + "join sales_order o on o.customer_id = c.id join delivery_order d on d.sales_order_id = o.id "
                    + "order by c.display_name", String.class)).containsExactly("4/4/4/4", "2/5/2/5", "1/-/1/-", "3/6/3/6");
        } finally {
            main.execute("drop database if exists " + db + " with (force)");
        }
    }

    private String mail(String name) {
        return tag.toLowerCase() + name + "@sls.ph";
    }

    private ResultActions importFile(String csv) throws Exception {
        return importFile(csv, "false");
    }

    private ResultActions importFile(String csv, String dryRun) throws Exception {
        return mvc.perform(multipart("/api/customers/import").file(new MockMultipartFile("file", "c.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8))).param("dryRun", dryRun).with(csrf(mvc)).with(admin));
    }
}
