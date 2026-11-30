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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class AccountsIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    RequestPostProcessor admin, accountant, sales, warehouse;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("adm", Role.ADMIN), Role.ADMIN);
        accountant = AccountingFixture.as(f.user("acc", Role.ACCOUNTANT), Role.ACCOUNTANT);
        sales = AccountingFixture.as(f.user("rep", Role.SALES), Role.SALES);
        warehouse = AccountingFixture.as(f.user("wh", Role.WAREHOUSE), Role.WAREHOUSE);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private String body(String name, String opening, String date) {
        return "{\"name\":\"" + f.tag + name + "\",\"kind\":\"BANK\",\"openingBalance\":" + opening
                + ",\"openingDate\":\"" + date + "\"}";
    }

    private ResultActions create(String name) throws Exception {
        return mvc.perform(post("/api/accounting/accounts").contentType("application/json")
                .content(body(name, "10000", "2001-01-01")).with(csrf(mvc)).with(admin));
    }

    @Test
    void adminCreatesAndListsAccounts() throws Exception {
        create("BDO").andExpect(status().isCreated());
        mvc.perform(get("/api/accounting/accounts").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='" + f.tag + "BDO')].balance").value(10000.00));
    }

    @Test
    void duplicateNameIsRefused() throws Exception {
        create("BDO").andExpect(status().isCreated());
        create("BDO").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void openingCannotChangeOnceMovementsExist() throws Exception {
        long id = f.account("Main", "500", LocalDate.of(2001, 1, 1));
        jdbc.update("insert into cash_movement (account_id, occurred_on, direction, amount, activity, line, source_type, "
                + "source_id) values (?, '2001-01-05', 'IN', 10, 'OPERATING', 'SALES', 'CUSTOMER_PAYMENT', 1)", id);
        mvc.perform(put("/api/accounting/accounts/" + id).contentType("application/json")
                        .content(body("Main", "500", "2001-02-01")).with(csrf(mvc)).with(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("openingDate"));
        mvc.perform(put("/api/accounting/accounts/" + id).contentType("application/json")
                        .content(body("Main", "900", "2001-01-01")).with(csrf(mvc)).with(admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("openingBalance"));
    }

    @Test
    void accountOptionsListActiveOnlyForAllStaff() throws Exception {
        f.account("Live", "0", LocalDate.of(2001, 1, 1));
        long old = f.account("Old", "0", LocalDate.of(2001, 1, 1));
        mvc.perform(post("/api/accounting/accounts/" + old + "/archive").with(csrf(mvc)).with(admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/accounting/account-options").with(sales)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='" + f.tag + "Live')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='" + f.tag + "Old')]").isEmpty());
        mvc.perform(get("/api/accounting/account-options").with(warehouse)).andExpect(status().isOk());
    }

    @Test
    void categoriesReadableByStaffWritableByBooks() throws Exception {
        String json = "{\"name\":\"" + f.tag + "Cat\",\"section\":\"OPERATING\"}";
        mvc.perform(get("/api/accounting/categories").with(sales)).andExpect(status().isOk());
        mvc.perform(post("/api/accounting/categories").contentType("application/json").content(json)
                .with(csrf(mvc)).with(sales)).andExpect(status().isForbidden());
        mvc.perform(post("/api/accounting/categories").contentType("application/json").content(json)
                .with(csrf(mvc)).with(accountant)).andExpect(status().isCreated());
    }

    @Test
    void accountsAreBooksOnly() throws Exception {
        mvc.perform(get("/api/accounting/accounts").with(sales)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounting/accounts").with(warehouse)).andExpect(status().isForbidden());
    }
}
