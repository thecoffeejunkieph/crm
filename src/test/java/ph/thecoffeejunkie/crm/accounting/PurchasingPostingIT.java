package ph.thecoffeejunkie.crm.accounting;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** Supplier payments and ad spend post into the chosen account; driven over HTTP. Ad spend sits in 2025 (the endpoint allows 24 months back). */
@IntegrationTest
class PurchasingPostingIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    RequestPostProcessor admin;
    long account;
    long supplier;
    long source;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("boss", Role.ADMIN), Role.ADMIN);
        account = f.account("Bank", "0", LocalDate.of(2000, 1, 1));
        supplier = f.supplier("S1");
        source = f.leadSource("Facebook");
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private ResultActions pay(String body) throws Exception {
        return mvc.perform(post("/api/suppliers/" + supplier + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content(body).with(csrf(mvc)).with(admin));
    }

    private ResultActions spend(String month, String body) throws Exception {
        return mvc.perform(put("/api/insights/ad-spend/" + source + "/" + month).contentType(MediaType.APPLICATION_JSON)
                .content(body).with(csrf(mvc)).with(admin));
    }

    private List<Map<String, Object>> movements(String type) {
        return jdbc.queryForList("select * from cash_movement where account_id = ? and source_type = ? order by id",
                account, type);
    }

    private List<Map<String, Object>> live(String type) {
        return movements(type).stream().filter(m -> m.get("reverses_id") == null && m.get("reversed_by") == null).toList();
    }

    @Test
    void supplierPaymentPostsAndDeleteReverses() throws Exception {
        String res = pay("{\"amount\":250.50,\"paidOn\":\"2001-03-15\",\"accountId\":" + account + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();
        assertThat(live("SUPPLIER_PAYMENT")).singleElement().satisfies(m -> {
            assertThat(m.get("direction")).isEqualTo("OUT");
            assertThat((BigDecimal) m.get("amount")).isEqualByComparingTo("250.50");
            assertThat(m.get("occurred_on").toString()).isEqualTo("2001-03-15");
            assertThat(m.get("line")).isEqualTo("SUPPLIER_PAYMENTS");
            assertThat(m.get("source_id")).isEqualTo(id);
            assertThat(m.get("description")).isEqualTo("Payment to " + f.tag + "S1");
        });
        mvc.perform(delete("/api/suppliers/" + supplier + "/payments/" + id).with(csrf(mvc)).with(admin))
                .andExpect(status().isNoContent());
        assertThat(live("SUPPLIER_PAYMENT")).isEmpty();
        assertThat(movements("SUPPLIER_PAYMENT")).hasSize(2);
    }

    @Test
    void supplierPaymentBeforeAccountOpenedIsNotPosted() throws Exception {
        account = f.account("Late", "0", LocalDate.of(2001, 3, 1));
        String res = pay("{\"amount\":250.50,\"paidOn\":\"2001-02-10\",\"accountId\":" + account + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();
        assertThat(movements("SUPPLIER_PAYMENT")).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from audit_event where action = 'CASH_NOT_POSTED' "
                + "and entity_type = 'SUPPLIER_PAYMENT' and entity_id = ?", Integer.class, id)).isEqualTo(1);
        mvc.perform(delete("/api/suppliers/" + supplier + "/payments/" + id).with(csrf(mvc)).with(admin))
                .andExpect(status().isNoContent());
        assertThat(movements("SUPPLIER_PAYMENT")).isEmpty();
    }

    private ResultActions reopen(String openingDate) throws Exception {
        return mvc.perform(put("/api/accounting/accounts/" + account).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + f.tag + "Late\",\"kind\":\"BANK\",\"openingBalance\":0,\"openingDate\":\""
                        + openingDate + "\"}").with(csrf(mvc)).with(admin));
    }

    @Test
    void openingDateCannotMoveEarlierOverMoneyCountedInTheOpeningBalance() throws Exception {
        account = f.account("Late", "0", LocalDate.of(2001, 3, 1));
        String res = pay("{\"amount\":250.50,\"paidOn\":\"2001-02-10\",\"accountId\":" + account + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        reopen("2001-02-01").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith(
                        "1 receipt(s)/payment(s) before 2001-03-01 were counted in the opening balance")));
        reopen("2001-02-11").andExpect(status().isOk());
        reopen("2001-02-01").andExpect(status().isUnprocessableContent());
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();
        mvc.perform(delete("/api/suppliers/" + supplier + "/payments/" + id).with(csrf(mvc)).with(admin))
                .andExpect(status().isNoContent());
        reopen("2001-02-01").andExpect(status().isOk()); // deleted: nothing left outside the book
    }

    @Test
    void supplierPaymentWithoutAccountIsRefused() throws Exception {
        pay("{\"amount\":10,\"paidOn\":\"2001-03-15\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("accountId"));
        assertThat(movements("SUPPLIER_PAYMENT")).isEmpty();
    }

    @Test
    void adSpendEditReversesThenReposts() throws Exception {
        spend("2025-04", "{\"amount\":700,\"accountId\":" + account + "}").andExpect(status().isOk());
        spend("2025-04", "{\"amount\":900,\"accountId\":" + account + "}").andExpect(status().isOk());
        assertThat(live("AD_SPEND")).singleElement().satisfies(m -> {
            assertThat(m.get("direction")).isEqualTo("OUT");
            assertThat((BigDecimal) m.get("amount")).isEqualByComparingTo("900.00");
            assertThat(m.get("occurred_on").toString()).isEqualTo("2025-04-30");
            assertThat(m.get("line")).isEqualTo("ADVERTISING");
            assertThat(m.get("description")).isEqualTo("Ad spend " + f.tag + "Facebook Apr 2025");
        });
        assertThat(movements("AD_SPEND")).hasSize(3); // 700 out, its reversal, 900 out
        assertThat(movements("AD_SPEND").stream().filter(m -> m.get("reversed_by") != null)).hasSize(1);
    }

    @Test
    void adSpendZeroLeavesNothingLive() throws Exception {
        spend("2025-05", "{\"amount\":700,\"accountId\":" + account + "}").andExpect(status().isOk());
        spend("2025-05", "{\"amount\":0}").andExpect(status().isOk());
        assertThat(live("AD_SPEND")).isEmpty();
        assertThat(movements("AD_SPEND")).hasSize(2);
    }

    @Test
    void adSpendWithoutAccountIsRefused() throws Exception {
        spend("2025-05", "{\"amount\":700}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("accountId"));
        assertThat(movements("AD_SPEND")).isEmpty();
    }

    @Test
    void adSpendClearReverses() throws Exception {
        spend("2025-06", "{\"amount\":700,\"accountId\":" + account + "}").andExpect(status().isOk());
        mvc.perform(delete("/api/insights/ad-spend/" + source + "/2025-06").with(csrf(mvc)).with(admin))
                .andExpect(status().isNoContent());
        assertThat(live("AD_SPEND")).isEmpty();
        assertThat(movements("AD_SPEND")).hasSize(2);
    }
}
