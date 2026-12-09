package ph.thecoffeejunkie.crm.sales;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.as;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.line;

/**
 * Verified customer payments and paid refunds post a cash movement. Lives in the sales test package because
 * SalesFixture is package-private; everything is driven over HTTP.
 */
@IntegrationTest
class SalesPostingIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.cache.CacheManager caches;

    SalesFixture f;
    long rep;
    long order; // 336.00
    long account;
    RequestPostProcessor asAdmin;

    @BeforeEach
    void seed() throws Exception {
        InvoicesIT.companySettings(jdbc, caches, "The Coffee Junkie Inc.", "123-456-789-000", "Makati City");
        f = new SalesFixture(jdbc, mvc);
        rep = f.user("rep", Role.SALES);
        asAdmin = as(f.user("boss", Role.ADMIN), Role.ADMIN);
        long customer = f.customer("acme", rep);
        long product = f.product("A", "112.00", null, "VATABLE");
        order = f.createdOrder(as(rep, Role.SALES), customer, line(product, "3"));
        f.setStatus(order, "CONFIRMED");
        account = f.account();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from accounting_period where month between '2001-01-01' and '2001-12-01'");
        f.cleanUp();
        InvoicesIT.companySettings(jdbc, caches, "", "", "");
    }

    private long pending(String cash, String withholding, String receivedOn) {
        return jdbc.queryForObject("insert into payment (order_id, status, method, cash_amount, withholding_amount, "
                + "received_on, submitted_by_type, submitted_by_id) values (?, 'PENDING', 'GCASH', ?::numeric, "
                + "?::numeric, ?::date, 'USER', ?) returning id", Long.class, order, cash, withholding, receivedOn, rep);
    }

    private ResultActions verify(long payment) throws Exception {
        long version = jdbc.queryForObject("select version from payment where id = ?", Long.class, payment);
        return mvc.perform(f.json(post("/api/payments/" + payment + "/verify"),
                "{\"version\":" + version + ",\"accountId\":" + account + "}").with(asAdmin));
    }

    private List<Map<String, Object>> movements(String type) {
        return jdbc.queryForList("select * from cash_movement where account_id = ? and source_type = ?", account, type);
    }

    @Test
    void verifyPostsCashIntoChosenAccount() throws Exception {
        long p = pending("330.00", "6.00", "2001-02-10"); // settles the 336.00 order: only the cash is posted
        verify(p).andExpect(status().isOk());
        assertThat(movements("CUSTOMER_PAYMENT")).singleElement().satisfies(m -> {
            assertThat(m.get("direction")).isEqualTo("IN");
            assertThat((BigDecimal) m.get("amount")).isEqualByComparingTo("330.00");
            assertThat(m.get("occurred_on").toString()).isEqualTo("2001-02-10");
            assertThat(m.get("source_id")).isEqualTo(p);
            assertThat(m.get("description")).asString().startsWith("Payment for ");
        });
    }

    @Test
    void allWithholdingPaymentMovesNoCash() throws Exception {
        verify(pending("0.00", "6.00", "2001-02-10")).andExpect(status().isOk());
        assertThat(movements("CUSTOMER_PAYMENT")).isEmpty();
    }

    @Test
    void adminRecordedPaymentPostsToo() throws Exception {
        String json = "{\"method\":\"CASH\",\"cashAmount\":100,\"withholdingAmount\":0,\"receivedOn\":\""
                + LocalDate.now() + "\",\"accountId\":" + account + "}";
        mvc.perform(multipart("/api/orders/" + order + "/payments")
                .file(new MockMultipartFile("payment", "", "application/json", json.getBytes()))
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(csrf(mvc)).with(asAdmin))
                .andExpect(status().isOk());
        assertThat(movements("CUSTOMER_PAYMENT")).singleElement()
                .satisfies(m -> assertThat((BigDecimal) m.get("amount")).isEqualByComparingTo("100.00"));
    }

    @Test
    void adminRecordWithoutAccountIsRefused() throws Exception {
        String json = "{\"method\":\"CASH\",\"cashAmount\":100,\"receivedOn\":\"" + LocalDate.now() + "\"}";
        mvc.perform(multipart("/api/orders/" + order + "/payments")
                .file(new MockMultipartFile("payment", "", "application/json", json.getBytes()))
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(csrf(mvc)).with(asAdmin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("accountId"));
        assertThat(jdbc.queryForObject("select count(*) from payment where order_id = ?", Integer.class, order))
                .isZero();
    }

    @Test
    void verifyIntoClosedMonthRollsBack() throws Exception {
        long p = pending("100.00", "0", "2001-04-10");
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-04-01', now())");
        verify(p).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("receivedOn"));
        assertThat(jdbc.queryForObject("select status from payment where id = ?", String.class, p))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select settled_amount from sales_order where id = ?", BigDecimal.class, order))
                .isEqualByComparingTo("0");
        assertThat(movements("CUSTOMER_PAYMENT")).isEmpty();
    }

    @Test
    void refundPayoutPostsOut() throws Exception {
        jdbc.update("insert into payment (order_id, status, method, cash_amount, received_on, submitted_by_type, "
                + "submitted_by_id) values (?, 'VERIFIED', 'CASH', 336.00, current_date, 'USER', ?)", order, rep);
        jdbc.update("update sales_order set settled_amount = total where id = ?", order);
        mvc.perform(f.json(post("/api/orders/" + order + "/invoice"), "{\"version\":" + f.version(order) + "}")
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(asAdmin)).andExpect(status().isOk());
        long id = SalesFixture.id(mvc.perform(f.json(post("/api/orders/" + order + "/refunds"),
                        "{\"kind\":\"MONEY_ONLY\",\"amount\":50.00,\"reason\":\"Goodwill\"}")
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(asAdmin)).andExpect(status().isCreated()));
        long version = jdbc.queryForObject("select version from refund where id = ?", Long.class, id);
        String json = "{\"method\":\"CASH\",\"paidOn\":\"" + LocalDate.now() + "\",\"accountId\":" + account
                + ",\"version\":" + version + "}";
        mvc.perform(multipart("/api/refunds/" + id + "/payout")
                .file(new MockMultipartFile("payout", "", "application/json", json.getBytes()))
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(csrf(mvc)).with(asAdmin))
                .andExpect(status().isOk());
        assertThat(movements("REFUND")).singleElement().satisfies(m -> {
            assertThat(m.get("direction")).isEqualTo("OUT");
            assertThat((BigDecimal) m.get("amount")).isEqualByComparingTo("50.00");
            assertThat(m.get("occurred_on").toString()).isEqualTo(LocalDate.now().toString());
            assertThat(m.get("description")).asString().startsWith("Refund CM-");
        });
    }

    /** An account opened 2001-03-01, tagged so cleanUp removes it. */
    private long lateAccount() {
        return jdbc.queryForObject("insert into cash_account (name, kind, opening_balance, opening_date) "
                + "values (?, 'BANK', 0, '2001-03-01') returning id", Long.class, f.tag + "LATE");
    }

    @Test
    void verifyBeforeAccountOpenedSettlesWithoutPosting() throws Exception {
        account = lateAccount();
        long p = pending("336.00", "0.00", "2001-02-10");
        verify(p).andExpect(status().isOk());
        assertThat(movements("CUSTOMER_PAYMENT")).isEmpty();
        assertThat(jdbc.queryForObject("select settled_amount from sales_order where id = ?", BigDecimal.class, order))
                .isEqualByComparingTo("336.00");
        assertThat(jdbc.queryForObject("select summary from audit_event where action = 'CASH_NOT_POSTED' "
                + "and entity_type = 'ORDER' and entity_id = ?", String.class, order))
                .startsWith("Received 2001-02-10, before ")
                .endsWith(" opened on 2001-03-01: counted in its opening balance, not posted.");
    }

    @Test
    void verifyOnOpeningDayStillPosts() throws Exception {
        account = lateAccount();
        verify(pending("336.00", "0.00", "2001-03-01")).andExpect(status().isOk());
        assertThat(movements("CUSTOMER_PAYMENT")).hasSize(1);
    }

    @Test
    void refundPaidBeforeAccountOpenedIsNotPosted() throws Exception {
        account = lateAccount();
        jdbc.update("insert into payment (order_id, status, method, cash_amount, received_on, submitted_by_type, "
                + "submitted_by_id) values (?, 'VERIFIED', 'CASH', 336.00, current_date, 'USER', ?)", order, rep);
        jdbc.update("update sales_order set settled_amount = total where id = ?", order);
        mvc.perform(f.json(post("/api/orders/" + order + "/invoice"), "{\"version\":" + f.version(order) + "}")
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(asAdmin)).andExpect(status().isOk());
        long id = SalesFixture.id(mvc.perform(f.json(post("/api/orders/" + order + "/refunds"),
                        "{\"kind\":\"MONEY_ONLY\",\"amount\":50.00,\"reason\":\"Goodwill\"}")
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(asAdmin)).andExpect(status().isCreated()));
        long version = jdbc.queryForObject("select version from refund where id = ?", Long.class, id);
        String json = "{\"method\":\"CASH\",\"paidOn\":\"2001-02-10\",\"accountId\":" + account
                + ",\"version\":" + version + "}";
        mvc.perform(multipart("/api/refunds/" + id + "/payout")
                .file(new MockMultipartFile("payout", "", "application/json", json.getBytes()))
                .header("Idempotency-Key", UUID.randomUUID().toString()).with(csrf(mvc)).with(asAdmin))
                .andExpect(status().isOk());
        assertThat(movements("REFUND")).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from audit_event where action = 'CASH_NOT_POSTED' "
                + "and entity_type = 'ORDER' and entity_id = ?", Integer.class, order)).isEqualTo(1);
    }
}
