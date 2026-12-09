package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class PeriodsIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    RequestPostProcessor admin, accountant;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("adm", Role.ADMIN), Role.ADMIN);
        accountant = AccountingFixture.as(f.user("acc", Role.ACCOUNTANT), Role.ACCOUNTANT);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private int audits(String action) {
        return jdbc.queryForObject("select count(*) from audit_event where action = ? and entity_type = 'ACCOUNTING_PERIOD'"
                + " and summary like '%2001%'", Integer.class, action);
    }

    @Test
    void accountantClosesAdminReopensWithReason() throws Exception {
        int closedBefore = audits("PERIOD_CLOSED"), reopenedBefore = audits("PERIOD_REOPENED");
        mvc.perform(post("/api/accounting/periods/2001-05/close").with(csrf(mvc)).with(accountant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.closed").value(true));

        mvc.perform(post("/api/accounting/periods/2001-05/reopen").contentType("application/json")
                .content("{\"reason\":\"typo\"}").with(csrf(mvc)).with(accountant)).andExpect(status().isForbidden());
        mvc.perform(post("/api/accounting/periods/2001-05/reopen").contentType("application/json")
                .content("{}").with(csrf(mvc)).with(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("reason"));
        mvc.perform(post("/api/accounting/periods/2001-05/reopen").contentType("application/json")
                .content("{\"reason\":\"typo\"}").with(csrf(mvc)).with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.closed").value(false))
                .andExpect(jsonPath("$.reopenReason").value("typo"));

        assertEquals(closedBefore + 1, audits("PERIOD_CLOSED"));
        assertEquals(reopenedBefore + 1, audits("PERIOD_REOPENED"));
    }

    @Test
    void listShowsTwelveMonths() throws Exception {
        mvc.perform(post("/api/accounting/periods/2001-02/close").with(csrf(mvc)).with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/accounting/periods?year=2001").with(accountant)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].closed").value(false))
                .andExpect(jsonPath("$[1].closed").value(true));
    }
}
