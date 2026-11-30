package ph.thecoffeejunkie.crm.accounting;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** Seeded in 2001 over the real endpoints; customer receipts post through CashPosting (what the verify listener does). */
@IntegrationTest
class CashFlowIT {

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final String MARCH = "from=2001-03-01&to=2001-03-31";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CashPosting posting;
    @Autowired TransactionTemplate tx;

    AccountingFixture f;
    long bank, cash, supplier, rent, equipment;
    RequestPostProcessor admin;
    long source = System.nanoTime() % 1_000_000_000L * 1000;

    @BeforeEach
    void seed() throws Exception {
        f = new AccountingFixture(jdbc, mvc);
        admin = AccountingFixture.as(f.user("adm", Role.ADMIN), Role.ADMIN);
        bank = f.account("Bank", "10000", LocalDate.of(2001, 1, 1));
        cash = f.account("Cash", "500", LocalDate.of(2001, 1, 1));
        supplier = f.supplier("S1");
        rent = f.category("Rent", CategorySection.OPERATING);
        equipment = f.category("Equip", CategorySection.ASSET_PURCHASE);

        receipt("2001-02-10", "1000.00");
        owner("CAPITAL_IN", bank, "5000", "2001-03-02");
        receipt("2001-03-12", "2240.00");
        send("/api/suppliers/" + supplier + "/payments",
                "{\"amount\":1500,\"paidOn\":\"2001-03-13\",\"accountId\":" + bank + "}");
        expense(rent, "2001-03-15", "5000");
        expense(equipment, "2001-03-16", "2000");
        send("/api/accounting/transfers", "{\"fromAccountId\":" + bank + ",\"toAccountId\":" + cash
                + ",\"amount\":300,\"transferredOn\":\"2001-03-20\"}");
        owner("DRAWING", cash, "200", "2001-03-25");
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private void receipt(String date, String amount) {
        tx.executeWithoutResult(s -> posting.post(new Posting(bank, LocalDate.parse(date), "receivedOn", Direction.IN,
                new BigDecimal(amount), Activity.OPERATING, CashLine.CUSTOMER_RECEIPTS, SourceType.CUSTOMER_PAYMENT,
                source++, f.tag + "receipt")));
    }

    private void owner(String kind, long account, String amount, String date) throws Exception {
        send("/api/accounting/owner-entries", "{\"kind\":\"" + kind + "\",\"accountId\":" + account + ",\"amount\":"
                + amount + ",\"entryDate\":\"" + date + "\"}");
    }

    private void expense(long category, String date, String gross) throws Exception {
        send("/api/accounting/expenses", "{\"spentOn\":\"" + date + "\",\"categoryId\":" + category
                + ",\"description\":\"x\",\"accountId\":" + bank + ",\"method\":\"CASH\",\"vatTreatment\":\"NON_VAT\","
                + "\"grossAmount\":" + gross + ",\"ewtPct\":0}");
    }

    private void send(String url, String body) throws Exception {
        mvc.perform(post(url).contentType("application/json").content(body).with(csrf(mvc)).with(admin))
                .andExpect(status().is2xxSuccessful());
    }

    private JsonNode flow(String query) throws Exception {
        return JSON.readTree(mvc.perform(get("/api/accounting/reports/cash-flow?" + query).with(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode account(JsonNode cf, long id) {
        for (JsonNode a : cf.get("accounts")) {
            if (a.get("accountId").asLong() == id) {
                return a;
            }
        }
        throw new AssertionError("account " + id + " missing");
    }

    private static void assertAccount(JsonNode a, String opening, String in, String out, String tin, String tout,
                                      String closing) {
        assertThat(a.get("opening").decimalValue()).as("opening").isEqualByComparingTo(opening);
        assertThat(a.get("in").decimalValue()).as("in").isEqualByComparingTo(in);
        assertThat(a.get("out").decimalValue()).as("out").isEqualByComparingTo(out);
        assertThat(a.get("transfersIn").decimalValue()).as("transfersIn").isEqualByComparingTo(tin);
        assertThat(a.get("transfersOut").decimalValue()).as("transfersOut").isEqualByComparingTo(tout);
        assertThat(a.get("closing").decimalValue()).as("closing").isEqualByComparingTo(closing);
    }

    private static Map<String, BigDecimal> rows(JsonNode section) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        section.forEach(r -> out.put(r.get("line").asText(), r.get("amount").decimalValue()));
        return out;
    }

    @Test
    void marchStatement() throws Exception {
        JsonNode cf = flow(MARCH);
        assertAccount(account(cf, bank), "11000", "7240", "8500", "0", "300", "9440");
        assertAccount(account(cf, cash), "500", "0", "200", "300", "0", "600");
        assertThat(rows(cf.get("operating"))).containsOnlyKeys("CUSTOMER_RECEIPTS", "SUPPLIER_PAYMENTS", "EXPENSES");
        assertThat(rows(cf.get("operating")).get("CUSTOMER_RECEIPTS")).isEqualByComparingTo("2240.00");
        assertThat(rows(cf.get("operating")).get("SUPPLIER_PAYMENTS")).isEqualByComparingTo("-1500.00");
        assertThat(rows(cf.get("operating")).get("EXPENSES")).isEqualByComparingTo("-5000.00");
        assertThat(rows(cf.get("investing"))).containsOnlyKeys("ASSET_PURCHASES");
        assertThat(rows(cf.get("investing")).get("ASSET_PURCHASES")).isEqualByComparingTo("-2000.00");
        assertThat(rows(cf.get("financing"))).containsOnlyKeys("OWNER_CAPITAL", "OWNER_DRAWINGS");
        assertThat(rows(cf.get("financing")).get("OWNER_CAPITAL")).isEqualByComparingTo("5000.00");
        assertThat(rows(cf.get("financing")).get("OWNER_DRAWINGS")).isEqualByComparingTo("-200.00");
        assertThat(cf.get("closed").asBoolean()).isFalse();
    }

    private BigDecimal statementClosing(long id) throws Exception {
        return JSON.readTree(mvc.perform(get("/api/accounting/accounts/" + id + "/statement?" + MARCH).with(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("closing").decimalValue();
    }

    @Test
    void closingsMatchStatements() throws Exception {
        JsonNode cf = flow(MARCH);
        for (long id : new long[] {bank, cash}) {
            assertThat(account(cf, id).get("closing").decimalValue()).isEqualByComparingTo(statementClosing(id));
        }
    }

    @Test
    void accountOpenedMidRangeKeepsItsOpeningBalance() throws Exception {
        for (String opened : new String[] {"2001-03-10", "2001-03-01"}) {
            long acct = f.account("Mid" + opened, "10000", LocalDate.parse(opened));
            jdbc.update("insert into cash_movement (account_id, occurred_on, direction, amount, activity, line, "
                    + "source_type, source_id, description) values (?, '2001-03-15', 'IN', 500, 'OPERATING', "
                    + "'CUSTOMER_RECEIPTS', 'CUSTOMER_PAYMENT', ?, ?)", acct, source++, f.tag + "mid");
            JsonNode a = account(flow(MARCH), acct);
            assertThat(a.get("opening").decimalValue()).isEqualByComparingTo("10000.00");
            assertThat(a.get("closing").decimalValue()).isEqualByComparingTo("10500.00");
            assertThat(a.get("closing").decimalValue()).isEqualByComparingTo(statementClosing(acct));
        }
    }

    @Test
    void totalsTieOut() throws Exception {
        JsonNode cf = flow(MARCH);
        BigDecimal sections = BigDecimal.ZERO;
        for (String s : new String[] {"operating", "investing", "financing"}) {
            for (BigDecimal v : rows(cf.get(s)).values()) {
                sections = sections.add(v);
            }
        }
        BigDecimal accounts = BigDecimal.ZERO;
        for (JsonNode a : cf.get("accounts")) {
            accounts = accounts.add(a.get("closing").decimalValue());
        }
        BigDecimal net = cf.get("netChange").decimalValue();
        assertThat(net).isEqualByComparingTo(sections);
        assertThat(net).isEqualByComparingTo("-1460.00");
        assertThat(cf.get("closing").decimalValue()).isEqualByComparingTo(cf.get("opening").decimalValue().add(net));
        assertThat(cf.get("closing").decimalValue()).isEqualByComparingTo(accounts);
    }

    @Test
    void unassignedRowAppearsWhenItMoved() throws Exception {
        jdbc.update("update cash_movement set line = 'CUSTOMER_RECEIPTS' where id = ?", f.movement(null, "2001-03-05", "IN", "40.00", "loose"));
        JsonNode cf = flow(MARCH);
        JsonNode u = null;
        for (JsonNode a : cf.get("accounts")) {
            if (a.get("accountId").isNull()) {
                u = a;
            }
        }
        assertThat(u).isNotNull();
        assertAccount(u, "0", "40", "0", "0", "0", "40");
    }

    @Test
    void archivedAccountStillReported() throws Exception {
        send("/api/accounting/accounts/" + cash + "/archive", "{}");
        JsonNode a = account(flow(MARCH), cash);
        assertThat(a.get("archived").asBoolean()).isTrue();
        assertThat(a.get("closing").decimalValue()).isEqualByComparingTo("600");
        mvc.perform(get("/api/accounting/accounts/" + cash + "/statement?" + MARCH).with(admin))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.closing").value(600.0));
    }

    @Test
    void csvDownloads() throws Exception {
        String flowCsv = mvc.perform(get("/api/accounting/reports/cash-flow.csv?" + MARCH).with(admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("cash-flow-2001-03-01-2001-03-31.csv")))
                .andReturn().getResponse().getContentAsString();
        assertThat(flowCsv).startsWith("Section,Line,Amount\r\nOpening cash,,")
                .contains("Operating,Customer receipts,2240.00", "Investing,Asset purchases,-2000.00",
                        "Financing,Owner drawings,-200.00", "Account,Status,Opening,In,Out",
                        f.tag + "Bank,,11000.00,7240.00,8500.00,0.00,300.00,9440.00");
        String stmt = mvc.perform(get("/api/accounting/accounts/" + bank + "/statement.csv?" + MARCH).with(admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString();
        assertThat(stmt).startsWith("Date,Description,Source,Source id,In,Out,Balance\r\n"
                + "2001-03-01,Balance brought forward,,,,,11000.00\r\n")
                .contains(",CUSTOMER_PAYMENT,").endsWith(",9440.00\r\n");
    }

    @Test
    void warehouseCannotRead() throws Exception {
        RequestPostProcessor wh = AccountingFixture.as(f.user("wh", Role.WAREHOUSE), Role.WAREHOUSE);
        for (String url : new String[] {"/api/accounting/reports/cash-flow?" + MARCH,
                "/api/accounting/reports/cash-flow.csv?" + MARCH,
                "/api/accounting/accounts/" + bank + "/statement.csv?" + MARCH}) {
            mvc.perform(get(url).with(wh)).andExpect(status().isForbidden());
        }
    }
}
