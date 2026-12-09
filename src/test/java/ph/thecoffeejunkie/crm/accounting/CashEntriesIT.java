package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class CashEntriesIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    RequestPostProcessor admin, accountant, sales;
    long bank, cash;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("adm", Role.ADMIN), Role.ADMIN);
        accountant = AccountingFixture.as(f.user("acc", Role.ACCOUNTANT), Role.ACCOUNTANT);
        sales = AccountingFixture.as(f.user("rep", Role.SALES), Role.SALES);
        bank = f.account("Bank", "0", LocalDate.of(2001, 1, 1));
        cash = f.account("Cash", "0", LocalDate.of(2001, 1, 1));
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private ResultActions transfer(long from, long to, RequestPostProcessor who) throws Exception {
        return mvc.perform(post("/api/accounting/transfers").contentType("application/json")
                .content("{\"fromAccountId\":" + from + ",\"toAccountId\":" + to
                        + ",\"amount\":250.50,\"transferredOn\":\"2001-03-05\"}").with(csrf(mvc)).with(who));
    }

    private long id(ResultActions r) throws Exception {
        return ((Number) com.jayway.jsonpath.JsonPath.read(
                r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions voidIt(String path, long id) throws Exception {
        return mvc.perform(post("/api/accounting/" + path + "/" + id + "/void").contentType("application/json")
                .content("{\"reason\":\"oops\"}").with(csrf(mvc)).with(admin));
    }

    private List<Map<String, Object>> movements(String type, long id) {
        return jdbc.queryForList("select * from cash_movement where source_type = ? and source_id = ? order by id",
                type, id);
    }

    @Test
    void transferMovesMoneyBetweenAccounts() throws Exception {
        long id = id(transfer(bank, cash, accountant).andExpect(status().isCreated()));
        List<Map<String, Object>> rows = movements("TRANSFER", id);
        assertEquals(2, rows.size());
        assertEquals("OUT", rows.get(0).get("direction"));
        assertEquals(bank, ((Number) rows.get(0).get("account_id")).longValue());
        assertEquals("IN", rows.get(1).get("direction"));
        assertEquals(cash, ((Number) rows.get(1).get("account_id")).longValue());
        assertEquals("TRANSFER", rows.get(0).get("activity"));
        assertEquals("TRANSFER", rows.get(0).get("line"));
        assertEquals("Transfer " + f.tag + "Bank → " + f.tag + "Cash", rows.get(0).get("description"));
    }

    @Test
    void transferToSameAccountIsRefused() throws Exception {
        transfer(bank, bank, admin).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("toAccountId"));
    }

    @Test
    void ownerEntriesMapToFinancingAndOtherIncome() throws Exception {
        Map<String, String[]> expected = Map.of(
                "CAPITAL_IN", new String[]{"IN", "FINANCING", "OWNER_CAPITAL"},
                "DRAWING", new String[]{"OUT", "FINANCING", "OWNER_DRAWINGS"},
                "LOAN_IN", new String[]{"IN", "FINANCING", "LOANS_IN"},
                "LOAN_REPAYMENT", new String[]{"OUT", "FINANCING", "LOAN_REPAYMENTS"},
                "OTHER_INCOME", new String[]{"IN", "OPERATING", "OTHER_INCOME"});
        for (var e : expected.entrySet()) {
            long id = id(mvc.perform(post("/api/accounting/owner-entries").contentType("application/json")
                    .content("{\"kind\":\"" + e.getKey() + "\",\"accountId\":" + bank
                            + ",\"amount\":100,\"entryDate\":\"2001-04-02\",\"notes\":\"n\"}")
                    .with(csrf(mvc)).with(admin)).andExpect(status().isCreated()));
            Map<String, Object> m = movements("OWNER_ENTRY", id).get(0);
            assertEquals(e.getValue()[0], m.get("direction"), e.getKey());
            assertEquals(e.getValue()[1], m.get("activity"), e.getKey());
            assertEquals(e.getValue()[2], m.get("line"), e.getKey());
        }
    }

    @Test
    void voidReversesBothTransferRows() throws Exception {
        long id = id(transfer(bank, cash, admin).andExpect(status().isCreated()));
        voidIt("transfers", id).andExpect(status().isOk());
        assertEquals(4, movements("TRANSFER", id).size());
        assertEquals(0, jdbc.queryForObject("select count(*) from cash_movement where source_type = 'TRANSFER' "
                + "and source_id = ? and reverses_id is null and reversed_by is null", Integer.class, id));
        assertNotNull(jdbc.queryForObject("select voided_on from cash_transfer where id = ?", Object.class, id));
        voidIt("transfers", id).andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void voidReversesOwnerEntry() throws Exception {
        long id = id(mvc.perform(post("/api/accounting/owner-entries").contentType("application/json")
                .content("{\"kind\":\"DRAWING\",\"accountId\":" + bank + ",\"amount\":100,\"entryDate\":\"2001-04-02\"}")
                .with(csrf(mvc)).with(admin)).andExpect(status().isCreated()));
        voidIt("owner-entries", id).andExpect(status().isOk());
        assertEquals(2, movements("OWNER_ENTRY", id).size());
        assertNotNull(jdbc.queryForObject("select voided_on from owner_entry where id = ?", Object.class, id));
    }

    @Test
    void salesCannotRecordTransfers() throws Exception {
        transfer(bank, cash, sales).andExpect(status().isForbidden());
    }
}
