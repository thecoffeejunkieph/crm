package ph.thecoffeejunkie.crm.sales;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.as;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.line;

@IntegrationTest
class ChangeTermsIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CacheManager caches;

    SalesFixture f;
    RequestPostProcessor asRep;
    RequestPostProcessor asAdmin;
    long order;
    Long madeTerm;

    @BeforeEach
    void seed() throws Exception {
        f = new SalesFixture(jdbc, mvc);
        long admin = f.user("adm", Role.ADMIN);
        long rep = f.user("rep", Role.SALES);
        long customer = f.customer("acme", rep);
        jdbc.update("update customer set credit_limit = 100000 where id = ?", customer);
        long product = f.product("A", "112.00", null, "VATABLE");
        asRep = as(rep, Role.SALES);
        asAdmin = as(admin, Role.ADMIN);
        f.stock(product, "10");
        order = f.createdOrder(asRep, customer, line(product, "3"));
        jdbc.update("update sales_order set payment_term_id = 2 where id = ?", order); // Net 15
        InvoicesIT.companySettings(jdbc, caches, "TCJ", "123", "Makati");
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
        InvoicesIT.companySettings(jdbc, caches, "", "", "");
        if (madeTerm != null) {
            jdbc.update("delete from payment_term where id = ?", madeTerm);
        }
    }

    private void confirm() throws Exception {
        f.transition(asRep, order, "confirm", null).andExpect(status().isOk());
    }

    private void invoice() throws Exception {
        mvc.perform(f.json(post("/api/orders/" + order + "/invoice"), "{\"version\":" + f.version(order) + "}")
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(asRep)).andExpect(status().isOk());
    }

    private ResultActions change(RequestPostProcessor who, long term, Long version, String reason) throws Exception {
        return mvc.perform(f.json(put("/api/orders/" + order + "/payment-terms"), "{\"paymentTermId\":" + term
                + (version == null ? "" : ",\"version\":" + version) + ",\"reason\":\"" + reason + "\"}").with(who));
    }

    private long auditCount() {
        return jdbc.queryForObject("select count(*) from audit_event where entity_type = 'ORDER' and entity_id = ? "
                + "and action = 'PAYMENT_TERMS_CHANGED' and summary = ?", Long.class, order,
                "Payment terms Net 15 → Net 30: customer asked");
    }

    @Test
    void confirmedOrderWithInvoiceRetimesDueDate() throws Exception {
        confirm();
        invoice();
        jdbc.update("update invoice set issued_at = '2001-02-01T00:00:00+08:00' where order_id = ?", order);
        change(asAdmin, 3, f.version(order), "customer asked").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermId").value(3));
        assertThat(jdbc.queryForObject("select due_date::text from invoice where order_id = ?", String.class, order))
                .isEqualTo("2001-03-03");
        assertThat(jdbc.queryForObject("select customer_snapshot->>'paymentTerms' from invoice where order_id = ?",
                String.class, order)).isEqualTo("Net 30");
        assertThat(jdbc.queryForObject("select due_date::text from sales_order where id = ?", String.class, order))
                .isEqualTo("2001-03-03");
        assertThat(auditCount()).isEqualTo(1);
    }

    @Test
    void changeTermsWithoutInvoiceOnlyAudits() throws Exception {
        confirm();
        change(asAdmin, 3, f.version(order), "customer asked").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentTermId").value(3));
        assertThat(jdbc.queryForObject("select count(*) from invoice where order_id = ?", Long.class, order)).isZero();
        assertThat(auditCount()).isEqualTo(1);
    }

    @Test
    void cancelledOrderIsRefused() throws Exception {
        confirm();
        f.setStatus(order, "CANCELLED");
        change(asAdmin, 3, f.version(order), "x").andExpect(status().isUnprocessableContent());
    }

    @Test
    void draftIsRefused() throws Exception {
        change(asAdmin, 3, f.version(order), "x").andExpect(status().isUnprocessableContent());
    }

    @Test
    void sameTermIsRefused() throws Exception {
        confirm();
        change(asAdmin, 2, f.version(order), "x").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void archivedTermIsRefused() throws Exception {
        confirm();
        madeTerm = jdbc.queryForObject("insert into payment_term (name, days, archived_at) values (?, 7, now()) "
                + "returning id", Long.class, f.tag + "Net 7");
        change(asAdmin, madeTerm, f.version(order), "x").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PAYMENT_TERM_ARCHIVED"));
    }

    @Test
    void blankReasonIs400() throws Exception {
        confirm();
        change(asAdmin, 3, f.version(order), " ").andExpect(status().isBadRequest());
    }

    @Test
    void repGets403() throws Exception {
        confirm();
        change(asRep, 3, f.version(order), "x").andExpect(status().isForbidden());
    }

    @Test
    void staleVersionIs409() throws Exception {
        confirm();
        change(asAdmin, 3, f.version(order) + 5, "x").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }
}
