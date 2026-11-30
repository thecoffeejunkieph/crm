package ph.thecoffeejunkie.crm.accounting;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** Final-review fixes: closed-month ad spend, category section lock, close only ended months, supplier name, EWT scale. */
@IntegrationTest
class FinalFixesIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    /** Ad spend accepts only the last 24 months, so the test uses last month and removes its period row itself. */
    static final YearMonth MONTH = YearMonth.now(ZoneId.of("Asia/Manila")).minusMonths(1);

    AccountingFixture f;
    RequestPostProcessor admin;
    long adminId, account, source;

    @BeforeEach
    void seed() {
        jdbc.update("delete from accounting_period where month = ?", MONTH.atDay(1)); // left by an aborted run
        f = new AccountingFixture(jdbc, mvc);
        adminId = f.user("adm", Role.ADMIN);
        admin = AccountingFixture.as(adminId, Role.ADMIN);
        account = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        source = f.leadSource("Fb");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from accounting_period where month = ?", MONTH.atDay(1));
        f.cleanUp();
    }

    private void putSpend(String amount, int expected) throws Exception {
        mvc.perform(put("/api/insights/ad-spend/" + source + "/" + MONTH).contentType("application/json")
                .content("{\"amount\":" + amount + ",\"accountId\":" + account + "}").with(csrf(mvc)).with(admin))
                .andExpect(status().is(expected));
    }

    private String spend() {
        return jdbc.queryForObject("select coalesce(max(amount)::text, 'none') from ad_spend where source_id = ?",
                String.class, source);
    }

    @Test
    void zeroingOrClearingAdSpendRefusedInClosedMonth() throws Exception {
        putSpend("500", 200);
        mvc.perform(post("/api/accounting/periods/" + MONTH + "/close").with(csrf(mvc)).with(admin)).andExpect(status().isOk());

        putSpend("0", 400);
        assertThat(spend()).isEqualTo("500.00");
        mvc.perform(delete("/api/insights/ad-spend/" + source + "/" + MONTH).with(csrf(mvc)).with(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("month"));
        assertThat(spend()).isEqualTo("500.00");
    }

    private void expense(long category, String status) {
        jdbc.update("insert into expense (number, spent_on, category_id, description, account_id, method, "
                + "vat_treatment, gross_amount, net_amount, input_vat, ewt_pct, ewt_amount, cash_paid, status, "
                + "recorded_by) values (?, '2001-03-10', ?, 'x', ?, 'CASH', 'VATABLE', 112, 100, 12, 0, 0, 112, ?, ?)",
                f.tag + "N" + System.nanoTime(), category, account, status, adminId);
    }

    private void updateCategory(long category, String name, String section, int expected) throws Exception {
        mvc.perform(put("/api/accounting/categories/" + category).contentType("application/json")
                .content("{\"name\":\"" + f.tag + name + "\",\"section\":\"" + section + "\"}")
                .with(csrf(mvc)).with(admin)).andExpect(status().is(expected));
    }

    @Test
    void sectionLockedOnceUsedByNonPendingExpense() throws Exception {
        long cat = f.category("Rent", CategorySection.OPERATING);
        updateCategory(cat, "A", "ASSET_PURCHASE", 200); // unused
        expense(cat, "PENDING");
        updateCategory(cat, "B", "OPERATING", 200); // only PENDING
        expense(cat, "APPROVED");
        updateCategory(cat, "C", "OPERATING", 200); // rename, same section
        mvc.perform(put("/api/accounting/categories/" + cat).contentType("application/json")
                .content("{\"name\":\"" + f.tag + "D\",\"section\":\"TAX_REMITTANCE\"}").with(csrf(mvc)).with(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("section"));
    }

    @Test
    void closeRefusedUntilMonthEnded() throws Exception {
        YearMonth now = YearMonth.now(ZoneId.of("Asia/Manila"));
        for (YearMonth m : new YearMonth[] {now, now.plusMonths(1)}) {
            mvc.perform(post("/api/accounting/periods/" + m + "/close").with(csrf(mvc)).with(admin))
                    .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("INVALID_STATE"))
                    .andExpect(jsonPath("$.detail").value(
                            m.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)) + " hasn't ended yet."));
        }
        assertThat(jdbc.queryForObject("select count(*) from accounting_period where month in (?, ?)", Integer.class,
                now.atDay(1), now.plusMonths(1).atDay(1))).isZero();
    }

    private String createExpense(Long supplier, String ewt) throws Exception {
        long cat = f.category("Goods" + System.nanoTime(), CategorySection.OPERATING);
        return mvc.perform(post("/api/accounting/expenses").contentType("application/json")
                .content("{\"spentOn\":\"2001-03-10\",\"categoryId\":" + cat + ",\"accountId\":" + account
                        + ",\"method\":\"CASH\"" + (supplier == null ? "" : ",\"supplierId\":" + supplier)
                        + ",\"vatTreatment\":\"VATABLE\",\"grossAmount\":112,\"ewtPct\":" + ewt + "}")
                .with(csrf(mvc)).with(admin)).andReturn().getResponse().getContentAsString();
    }

    @Test
    void supplierExpenseShowsSupplierName() throws Exception {
        long supplier = f.supplier("S1");
        String json = createExpense(supplier, "0");
        assertThat((String) JsonPath.read(json, "$.supplierName")).isEqualTo("Supplier S1");
        long id = ((Number) JsonPath.read(json, "$.id")).longValue();
        mvc.perform(get("/api/accounting/expenses/" + id).with(admin))
                .andExpect(jsonPath("$.supplierName").value("Supplier S1"));
        mvc.perform(get("/api/accounting/expenses").param("accountId", String.valueOf(account)).with(admin))
                .andExpect(jsonPath("$.content[0].supplierName").value("Supplier S1"));
        assertThat((Object) JsonPath.read(createExpense(null, "0"), "$.supplierName")).isNull();
    }

    @Test
    void ewtPctLimitedToTwoDecimals() throws Exception {
        long cat = f.category("Rent", CategorySection.OPERATING);
        mvc.perform(post("/api/accounting/expenses").contentType("application/json")
                .content("{\"spentOn\":\"2001-03-10\",\"categoryId\":" + cat + ",\"accountId\":" + account
                        + ",\"method\":\"CASH\",\"vatTreatment\":\"VATABLE\",\"grossAmount\":112,\"ewtPct\":2.123}")
                .with(csrf(mvc)).with(admin)).andExpect(status().isBadRequest());
    }
}
