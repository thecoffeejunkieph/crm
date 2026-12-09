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

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class AccountStatementIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    RequestPostProcessor admin;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("adm", Role.ADMIN), Role.ADMIN);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private String url(Object id, String from, String to) {
        return "/api/accounting/accounts/" + id + "/statement?from=" + from + "&to=" + to;
    }

    private String assignBody(long account, long... ids) {
        StringBuilder b = new StringBuilder();
        for (long i : ids) {
            b.append(b.length() == 0 ? "" : ",").append(i);
        }
        return "{\"movementIds\":[" + b + "],\"accountId\":" + account + "}";
    }

    @Test
    void statementRunsBalanceFromOpening() throws Exception {
        long acc = f.account("Main", "10000", LocalDate.of(2001, 1, 1));
        f.movement(acc, "2001-03-02", "IN", "2000", "in");
        f.movement(acc, "2001-03-05", "OUT", "500", "out");
        mvc.perform(get(url(acc, "2001-03-01", "2001-03-31")).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.opening").value(10000.00))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].in").value(2000.00))
                .andExpect(jsonPath("$.lines[0].balance").value(12000.00))
                .andExpect(jsonPath("$.lines[1].out").value(500.00))
                .andExpect(jsonPath("$.lines[1].balance").value(11500.00))
                .andExpect(jsonPath("$.closing").value(11500.00))
                .andExpect(jsonPath("$.closed").value(false));
    }

    @Test
    void openingDateInsideRangeIsFirstLine() throws Exception {
        long acc = f.account("Main", "10000", LocalDate.of(2001, 3, 1));
        f.movement(acc, "2001-03-02", "IN", "2000", "in");
        mvc.perform(get(url(acc, "2001-03-01", "2001-03-31")).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.opening").value(0))
                .andExpect(jsonPath("$.lines[0].description").value("Opening balance"))
                .andExpect(jsonPath("$.lines[0].in").value(10000.00))
                .andExpect(jsonPath("$.lines[0].balance").value(10000.00))
                .andExpect(jsonPath("$.lines[1].balance").value(12000.00))
                .andExpect(jsonPath("$.closing").value(12000.00));
    }

    @Test
    void unassignedStatementAndAssign() throws Exception {
        long acc = f.account("Main", "10000", LocalDate.of(2001, 1, 1));
        long a = f.movement(null, "2001-03-02", "IN", "300", "ua");
        long b = f.movement(null, "2001-03-03", "OUT", "100", "ub");
        mvc.perform(get(url("unassigned", "2001-03-01", "2001-03-31")).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.accountName").value("Unassigned"))
                .andExpect(jsonPath("$.lines[?(@.movementId==" + a + ")].in").value(300.00));
        mvc.perform(post("/api/accounting/movements/assign").contentType("application/json")
                        .content(assignBody(acc, a, b)).with(csrf(mvc)).with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assigned").value(2));
        mvc.perform(get(url(acc, "2001-03-01", "2001-03-31")).with(admin))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.closing").value(10200.00));
        mvc.perform(get("/api/accounting/accounts").with(admin))
                .andExpect(jsonPath("$[?(@.id==" + acc + ")].balance").value(10200.00));
        mvc.perform(get(url("unassigned", "2001-03-01", "2001-03-31")).with(admin))
                .andExpect(jsonPath("$.lines[?(@.movementId==" + a + ")]").isEmpty());
    }

    @Test
    void assignRefusesClosedMonthAndAssignedRows() throws Exception {
        long acc = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        long other = f.account("Other", "0", LocalDate.of(2001, 1, 1));
        long late = f.account("Late", "0", LocalDate.of(2001, 6, 1));
        long open = f.movement(null, "2001-03-02", "IN", "50", "open");
        long closed = f.movement(null, "2001-04-02", "IN", "50", "closed");
        long taken = f.movement(other, "2001-03-02", "IN", "50", "taken");
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-04-01', now())");
        String[] bad = {assignBody(acc, closed), assignBody(acc, taken), assignBody(acc, open, taken),
                assignBody(late, open)};
        for (String body : bad) {
            mvc.perform(post("/api/accounting/movements/assign").contentType("application/json").content(body)
                            .with(csrf(mvc)).with(admin))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("movementIds"));
        }
        mvc.perform(post("/api/accounting/movements/assign").contentType("application/json")
                        .content(assignBody(acc, open)).with(csrf(mvc)).with(admin)).andExpect(status().isOk());
    }

    @Test
    void balanceIncludesAllMovementsToDate() throws Exception {
        long acc = f.account("Main", "10000", LocalDate.of(2001, 1, 1));
        f.movement(acc, "2001-03-02", "IN", "2000", "in");
        f.movement(acc, "2001-03-05", "OUT", "500", "out");
        f.movement(acc, "2099-01-01", "IN", "777", "future");
        mvc.perform(get("/api/accounting/accounts").with(admin))
                .andExpect(jsonPath("$[?(@.id==" + acc + ")].balance").value(11500.00));
    }

    @Test
    void closedFlagWhenEveryMonthClosed() throws Exception {
        long acc = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-03-01', now()), "
                + "('2001-04-01', now())");
        mvc.perform(get(url(acc, "2001-03-10", "2001-04-20")).with(admin)).andExpect(jsonPath("$.closed").value(true));
        mvc.perform(get(url(acc, "2001-03-10", "2001-05-20")).with(admin)).andExpect(jsonPath("$.closed").value(false));
    }
}
