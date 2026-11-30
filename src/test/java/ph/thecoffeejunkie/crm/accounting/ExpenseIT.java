package ph.thecoffeejunkie.crm.accounting;

import com.jayway.jsonpath.JsonPath;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class ExpenseIT {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    long adminId, account, opex, asset, tax;
    RequestPostProcessor admin, rep, otherRep;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        adminId = f.user("adm", Role.ADMIN);
        admin = AccountingFixture.as(adminId, Role.ADMIN);
        rep = AccountingFixture.as(f.user("rep", Role.SALES), Role.SALES);
        otherRep = AccountingFixture.as(f.user("rep2", Role.SALES), Role.SALES);
        account = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        opex = f.category("Rent", CategorySection.OPERATING);
        asset = f.category("Equip", CategorySection.ASSET_PURCHASE);
        tax = f.category("Vat", CategorySection.TAX_REMITTANCE);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private String body(long category, String date, String gross, String ewt) {
        return "{\"spentOn\":\"" + date + "\",\"categoryId\":" + category + ",\"description\":\"x\",\"accountId\":"
                + account + ",\"method\":\"CASH\",\"vatTreatment\":\"VATABLE\",\"grossAmount\":" + gross
                + ",\"ewtPct\":" + ewt + "}";
    }

    private ResultActions create(RequestPostProcessor who, long category, String date) throws Exception {
        return mvc.perform(post("/api/accounting/expenses").contentType("application/json")
                .content(body(category, date, "1120.00", "2")).with(csrf(mvc)).with(who));
    }

    private long createId(RequestPostProcessor who, long category) throws Exception {
        String json = create(who, category, "2001-03-10").andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private List<Map<String, Object>> movements(long expenseId) {
        return jdbc.queryForList("select direction, amount, activity, line from cash_movement "
                + "where source_type = 'EXPENSE' and source_id = ?", expenseId);
    }

    private static RequestPostProcessor asPut() {
        return r -> {
            r.setMethod("PUT");
            return r;
        };
    }

    @Test
    void adminExpensePostsAtOnce() throws Exception {
        String json = create(admin, opex, "2001-03-10").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.number").value(matchesPattern("EXP-\\d{4}-\\d{5}")))
                .andExpect(jsonPath("$.netAmount").value(1000.00)).andExpect(jsonPath("$.cashPaid").value(1100.00))
                .andReturn().getResponse().getContentAsString();
        var m = movements(((Number) JsonPath.read(json, "$.id")).longValue());
        assertThat(m).hasSize(1);
        assertThat(m.getFirst().get("direction")).isEqualTo("OUT");
        assertThat(m.getFirst().get("amount")).hasToString("1100.00");
        assertThat(m.getFirst().get("line")).isEqualTo("EXPENSES");
    }

    @Test
    void assetPurchaseIsInvesting() throws Exception {
        var m = movements(createId(admin, asset));
        assertThat(m.getFirst().get("activity")).isEqualTo("INVESTING");
        assertThat(m.getFirst().get("line")).isEqualTo("ASSET_PURCHASES");
    }

    @Test
    void taxRemittanceIsTaxes() throws Exception {
        var m = movements(createId(admin, tax));
        assertThat(m.getFirst().get("activity")).isEqualTo("OPERATING");
        assertThat(m.getFirst().get("line")).isEqualTo("TAXES");
    }

    @Test
    void staffExpenseWaitsAndNotifiesAdmins() throws Exception {
        long id = createId(rep, opex);
        mvc.perform(get("/api/accounting/expenses/" + id).with(rep)).andExpect(jsonPath("$.status").value("PENDING"));
        assertThat(movements(id)).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from notification where type = 'EXPENSE_SUBMITTED' "
                + "and entity_type = 'EXPENSE' and entity_id = ? and recipient_user_id = ?", Integer.class, id, adminId))
                .isEqualTo(1);
    }

    @Test
    void staffSeesOnlyOwn() throws Exception {
        long mine = createId(rep, opex);
        createId(otherRep, opex);
        mvc.perform(get("/api/accounting/expenses").param("accountId", String.valueOf(account)).with(rep))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(mine));
        mvc.perform(get("/api/accounting/expenses").param("accountId", String.valueOf(account)).with(admin))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void staffCannotReachOthersExpenses() throws Exception {
        long id = createId(otherRep, opex);
        String url = "/api/accounting/expenses/" + id;
        mvc.perform(get(url).with(rep)).andExpect(status().isNotFound());
        mvc.perform(put(url).contentType("application/json").content(body(opex, "2001-03-10", "10", "0"))
                .with(csrf(mvc)).with(rep)).andExpect(status().isNotFound());
        mvc.perform(delete(url).with(csrf(mvc)).with(rep)).andExpect(status().isNotFound());
        mvc.perform(multipart(url + "/receipt").file(new MockMultipartFile("file", "r.png", "image/png", PNG))
                .with(asPut()).with(csrf(mvc)).with(rep)).andExpect(status().isNotFound());
    }

    @Test
    void approvedExpenseCannotBeEdited() throws Exception {
        long id = createId(admin, opex);
        mvc.perform(put("/api/accounting/expenses/" + id).contentType("application/json")
                        .content(body(opex, "2001-03-10", "10", "0")).with(csrf(mvc)).with(admin))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void receiptUploadReturnsUrl() throws Exception {
        long id = createId(rep, opex);
        mvc.perform(multipart("/api/accounting/expenses/" + id + "/receipt")
                        .file(new MockMultipartFile("file", "r.png", "image/png", PNG))
                        .with(asPut()).with(csrf(mvc)).with(rep))
                .andExpect(status().isOk()).andExpect(jsonPath("$.receiptUrl").value(notNullValue()));
    }

    @Test
    void closedMonthRefusesBooksExpense() throws Exception {
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-03-01', now())");
        create(admin, opex, "2001-03-10").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("spentOn"));
        assertThat(jdbc.queryForObject("select count(*) from expense where account_id = ?", Integer.class, account))
                .isZero();
    }
}
