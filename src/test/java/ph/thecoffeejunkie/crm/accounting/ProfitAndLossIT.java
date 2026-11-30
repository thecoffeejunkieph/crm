package ph.thecoffeejunkie.crm.accounting;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class ProfitAndLossIT {

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    long adminId, account, warehouse;
    RequestPostProcessor admin;
    int seq;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        adminId = f.user("adm", Role.ADMIN);
        admin = AccountingFixture.as(adminId, Role.ADMIN);
        account = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        jdbc.update("insert into warehouse (code, name, is_default) select ?, 'PnL', true where not exists "
                + "(select 1 from warehouse where archived_at is null)", f.tag + "WH");
        warehouse = jdbc.queryForObject("select id from warehouse where archived_at is null order by id limit 1",
                Long.class);
    }

    @AfterEach
    void cleanUp() {
        String orders = "select id from sales_order where number like '" + f.tag + "%'";
        jdbc.update("delete from refund where order_id in (" + orders + ")");
        jdbc.update("update invoice set replaced_by_id = null where order_id in (" + orders + ")");
        jdbc.update("delete from invoice where order_id in (" + orders + ")");
        jdbc.update("delete from order_line where order_id in (" + orders + ")");
        jdbc.update("delete from sales_order where number like ?", f.tag + "%");
        jdbc.update("delete from customer where display_name like ?", f.tag + "%");
        jdbc.update("delete from product where sku like ?", f.tag + "%");
        jdbc.update("delete from warehouse where code like ?", f.tag + "%");
        f.cleanUp();
    }

    // --- seeding ---------------------------------------------------------------------------------------------------

    /** An order with one VATABLE line ({@code unitCost} may be null); returns {orderId, lineId}. */
    private long[] order(String treatment, String qty, String lineTotal, String unitCost) {
        long customer = jdbc.queryForObject("insert into customer (type, display_name, tin, address, payment_terms, "
                + "tax_treatment) values ('BUSINESS', ?, '111-222-333', 'Makati', 'NET_30', ?) returning id", Long.class,
                f.tag + "C" + seq++, treatment);
        long order = jdbc.queryForObject("insert into sales_order (number, customer_id, status, payment_terms, "
                + "created_by, ship_from_warehouse_id) values (?, ?, 'FULFILLED', 'NET_30', ?, ?) returning id",
                Long.class, f.tag + "-SO" + seq++, customer, adminId, warehouse);
        return new long[] {order, line(order, qty, lineTotal, unitCost)};
    }

    private long line(long order, String qty, String lineTotal, String unitCost) {
        long product = jdbc.queryForObject("insert into product (sku, name, unit, price, cost, tax_class) "
                + "values (?, 'P', 'PC', 112, ?::numeric, 'VATABLE') returning id", Long.class, f.tag + "P" + seq++, unitCost);
        return jdbc.queryForObject("insert into order_line (order_id, position, product_id, description, unit, qty, "
                + "unit_price, tax_class, line_total, unit_cost) values (?, 0, ?, 'L', 'PC', ?::numeric, 112, 'VATABLE', "
                + "?::numeric, ?::numeric) returning id", Long.class, order, product, qty, lineTotal, unitCost);
    }

    /**
     * Times are Manila wall-clock; a non-null {@code voidedAt} makes the invoice VOID. Cost is frozen from the order's
     * lines as they are now, as InvoiceService does at issue.
     */
    private long invoice(long order, String issuedAt, String vatable, String vat, String exempt, String voidedAt) {
        return jdbc.queryForObject("insert into invoice (number, order_id, order_revision, status, issued_at, due_date, "
                + "customer_snapshot, lines_snapshot, vatable_sales, vat, vat_exempt_sales, zero_rated_sales, shipping_fee, "
                + "total, voided_at, issued_by, cogs_amount, missing_cost_lines) values (?, ?, 0, ?, "
                + "?::timestamp at time zone 'Asia/Manila', '2001-12-31', '{}', '[]', ?::numeric, ?::numeric, ?::numeric, "
                + "0, 0, ?::numeric + ?::numeric + ?::numeric, ?::timestamp at time zone 'Asia/Manila', ?, "
                + "(select coalesce(round(sum(unit_cost * qty), 2), 0) from order_line where order_id = ?), "
                + "(select count(*) from order_line where order_id = ? and unit_cost is null)) returning id", Long.class,
                f.tag + "-SI" + seq++, order, voidedAt == null ? "ISSUED" : "VOID", issuedAt, vatable, vat, exempt,
                vatable, vat, exempt, voidedAt, adminId, order, order);
    }

    private long refund(long order, long invoice, String kind, String amount, String memoClass, String paidOn) {
        return jdbc.queryForObject("insert into refund (order_id, kind, amount, reason, status, paid_on, invoice_id, "
                + "memo_tax_class, requested_by) values (?, ?, ?::numeric, 'test', 'PAID', ?::date, ?, ?, ?) returning id",
                Long.class, order, kind, amount, paidOn, invoice, memoClass, adminId);
    }

    private void refundLine(long refund, long orderLine, String qty, String disposition, String amount) {
        jdbc.update("insert into refund_line (refund_id, order_line_id, warehouse_id, qty, disposition, amount) "
                + "values (?, ?, ?, ?::numeric, ?, ?::numeric)", refund, orderLine, warehouse, qty, disposition, amount);
    }

    private void expense(long category, String spentOn, String vat, String gross, String status) {
        jdbc.update("insert into expense (number, spent_on, category_id, description, account_id, method, vat_treatment, "
                + "gross_amount, net_amount, cash_paid, status) values (?, ?::date, ?, 'x', ?, 'CASH', ?, ?::numeric, "
                + "case when ? = 'VATABLE' then round(?::numeric / 1.12, 2) else ?::numeric end, ?::numeric, ?)",
                f.tag + "-EXP" + seq++, spentOn, category, account, vat, gross, vat, gross, gross, gross, status);
    }

    private long seeded(String name) {
        return jdbc.queryForObject("select id from expense_category where name = ?", Long.class, name);
    }

    // --- reading ---------------------------------------------------------------------------------------------------

    private JsonNode pnl(String month) throws Exception {
        String body = mvc.perform(get("/api/accounting/reports/pnl?month=" + month).with(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body);
    }

    private static Map<String, JsonNode> lines(JsonNode report) {
        Map<String, JsonNode> out = new HashMap<>();
        report.get("lines").forEach(l -> out.put(l.get("key").asText(), l));
        return out;
    }

    private static void assertLine(Map<String, JsonNode> lines, String key, String thisMonth, String lastMonth,
                                   String ytd) {
        JsonNode l = lines.get(key);
        assertThat(l).as(key).isNotNull();
        assertThat(l.get("thisMonth").decimalValue()).as(key + " thisMonth").isEqualByComparingTo(thisMonth);
        assertThat(l.get("lastMonth").decimalValue()).as(key + " lastMonth").isEqualByComparingTo(lastMonth);
        assertThat(l.get("change").decimalValue()).as(key + " change")
                .isEqualByComparingTo(l.get("thisMonth").decimalValue().subtract(l.get("lastMonth").decimalValue()));
        assertThat(l.get("ytd").decimalValue()).as(key + " ytd").isEqualByComparingTo(ytd);
    }

    /** The brief's March 2001 fixture. Returns the tagged OTHER category id. */
    private long seedMarch() throws Exception {
        long[] x = order("REGULAR", "20", "2240.00", "60.00");
        long xInv = invoice(x[0], "2001-03-10 10:00", "2000.00", "240.00", "0", null);
        long[] z = order("REGULAR", "1", "112.00", null);
        invoice(z[0], "2001-03-11 10:00", "100.00", "12.00", "0", null);
        long[] y = order("REGULAR", "5", "560.00", "60.00");
        invoice(y[0], "2001-02-20 10:00", "500.00", "60.00", "0", "2001-03-05 10:00");

        refund(x[0], xInv, "MONEY_ONLY", "112.00", "VATABLE", "2001-03-15");
        refundLine(refund(x[0], xInv, "GOODS_RETURN", "224.00", null, "2001-03-16"), x[1], "2", "RESTOCK", "224.00");
        refundLine(refund(x[0], xInv, "GOODS_RETURN", "112.00", null, "2001-03-17"), x[1], "1", "DAMAGED", "112.00");

        long other = f.category("Interest", CategorySection.OTHER);
        expense(seeded("Freight-in"), "2001-03-03", "VATABLE", "112.00", "APPROVED");
        expense(seeded("Rent"), "2001-03-01", "NON_VAT", "5000.00", "APPROVED");
        expense(seeded("Equipment"), "2001-03-04", "NON_VAT", "2000.00", "APPROVED");
        expense(seeded("VAT payment"), "2001-03-20", "NON_VAT", "3000.00", "APPROVED");
        expense(other, "2001-03-21", "NON_VAT", "50.00", "APPROVED");
        expense(seeded("Supplies"), "2001-03-22", "NON_VAT", "999.00", "PENDING");
        jdbc.update("insert into ad_spend (source_id, month, amount, updated_by) values (?, '2001-03-01', 700, ?)",
                f.leadSource("FB"), adminId);
        jdbc.update("insert into owner_entry (kind, account_id, amount, entry_date) values "
                + "('OTHER_INCOME', ?, 30, '2001-03-20')", account);
        return other;
    }

    // --- tests -----------------------------------------------------------------------------------------------------

    @Test
    void marchNumbers() throws Exception {
        long other = seedMarch();
        JsonNode report = pnl("2001-03");
        Map<String, JsonNode> l = lines(report);
        long freight = seeded("Freight-in");
        long rent = seeded("Rent");
        assertLine(l, "sales", "1600.00", "500.00", "2100.00");
        assertLine(l, "returns", "400.00", "0.00", "400.00");
        assertLine(l, "net_revenue", "1200.00", "500.00", "1700.00");
        assertLine(l, "cogs", "780.00", "300.00", "1080.00");
        assertLine(l, "cos:" + freight, "100.00", "0.00", "100.00");
        assertLine(l, "gross_profit", "320.00", "200.00", "520.00");
        assertLine(l, "opex:" + rent, "5000.00", "0.00", "5000.00");
        assertLine(l, "advertising", "700.00", "0.00", "700.00");
        assertLine(l, "operating_income", "-5380.00", "200.00", "-5180.00");
        assertLine(l, "other_income", "30.00", "0.00", "30.00");
        assertLine(l, "other:" + other, "50.00", "0.00", "50.00");
        assertLine(l, "net_income", "-5400.00", "200.00", "-5200.00");
        assertThat(l.get("gross_margin_pct").get("thisMonth").decimalValue()).isEqualByComparingTo("26.7");
        assertThat(l.get("gross_margin_pct").get("lastMonth").decimalValue()).isEqualByComparingTo("40.0");
        assertThat(l.get("gross_margin_pct").get("ytd").decimalValue()).isEqualByComparingTo("30.6");

        assertThat(l).doesNotContainKeys("opex:" + seeded("Equipment"), "other:" + seeded("Equipment"),
                "cos:" + seeded("Equipment"), "opex:" + seeded("VAT payment"), "other:" + seeded("VAT payment"),
                "opex:" + seeded("Supplies"));
        List<String> keys = report.findValuesAsText("key");
        assertThat(keys).containsExactly("sales", "returns", "net_revenue", "cogs", "cos:" + freight, "gross_profit",
                "gross_margin_pct", "opex:" + rent, "advertising", "operating_income", "other_income",
                "other:" + other, "net_income");
        assertThat(l.get("cos:" + freight).get("label").asText()).isEqualTo("Freight-in");

        JsonNode w = report.get("warnings");
        assertThat(w.get("missingCostLines").asInt()).isEqualTo(1);
        assertThat(w.get("pendingExpenses").asInt()).isEqualTo(1);
        assertThat(w.get("monthOpen").asBoolean()).isTrue();
        assertThat(report.get("month").asText()).isEqualTo("2001-03");
        assertThat(report.get("closed").asBoolean()).isFalse();
    }

    @Test
    void voidInLaterMonthCountsInVoidMonth() throws Exception {
        long[] y = order("REGULAR", "5", "560.00", "60.00");
        // 06:00 Manila on 1 March is still 28 February in UTC: the void must land in March.
        invoice(y[0], "2001-02-20 10:00", "500.00", "60.00", "0", "2001-03-01 06:00");
        Map<String, JsonNode> feb = lines(pnl("2001-02"));
        assertThat(feb.get("sales").get("thisMonth").decimalValue()).isEqualByComparingTo("500.00");
        assertThat(feb.get("cogs").get("thisMonth").decimalValue()).isEqualByComparingTo("300.00");
        Map<String, JsonNode> mar = lines(pnl("2001-03"));
        assertLine(mar, "sales", "-500.00", "500.00", "0.00");
        assertLine(mar, "cogs", "-300.00", "300.00", "0.00");
    }

    @Test
    void voidedExpenseCountsInVoidMonth() throws Exception {
        long cat = f.category("Cleaning", CategorySection.OPERATING);
        String body = "{\"spentOn\":\"2001-07-15\",\"categoryId\":" + cat + ",\"description\":\"x\",\"accountId\":"
                + account + ",\"method\":\"CASH\",\"vatTreatment\":\"VATABLE\",\"grossAmount\":1120.00}";
        String json = mvc.perform(post("/api/accounting/expenses").contentType("application/json").content(body)
                .with(csrf(mvc)).with(admin)).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        long id = ((Number) JsonPath.read(json, "$.id")).longValue();
        mvc.perform(post("/api/accounting/expenses/" + id + "/void").contentType("application/json")
                .content("{\"reason\":\"duplicate\"}").with(csrf(mvc)).with(admin)).andExpect(status().isOk());

        assertLine(lines(pnl("2001-07")), "opex:" + cat, "1000.00", "0.00", "1000.00");
        String now = YearMonth.now(ZoneId.of("Asia/Manila")).toString();
        assertThat(lines(pnl(now)).get("opex:" + cat).get("thisMonth").decimalValue())
                .isEqualByComparingTo("-1000.00");
    }

    @Test
    void exemptInvoiceReturnKeepsFullAmount() throws Exception {
        long[] o = order("VAT_EXEMPT", "1", "112.00", "60.00");
        long inv = invoice(o[0], "2001-05-10 10:00", "0", "0", "112.00", null);
        refund(o[0], inv, "MONEY_ONLY", "112.00", "VATABLE", "2001-05-12");
        // No invoice cited: cash only, never on the P&L.
        jdbc.update("insert into refund (order_id, kind, amount, reason, status, paid_on, requested_by) "
                + "values (?, 'MONEY_ONLY', 50, 'test', 'PAID', '2001-05-13', ?)", o[0], adminId);
        Map<String, JsonNode> l = lines(pnl("2001-05"));
        assertThat(l.get("returns").get("thisMonth").decimalValue()).isEqualByComparingTo("112.00");
        assertThat(l.get("sales").get("thisMonth").decimalValue()).isEqualByComparingTo("112.00");
        assertThat(l.get("gross_margin_pct").get("lastMonth").isNull()).isTrue();
    }

    @Test
    void revisionAfterInvoiceKeepsEarlierMonthsCogs() throws Exception {
        long[] a = order("REGULAR", "10", "1120.00", "60.00");
        long first = invoice(a[0], "2001-02-10 10:00", "1000.00", "120.00", "0", null);
        // What OrderService.revise does in March: lines change in place, then void and reissue.
        jdbc.update("update order_line set qty = 5, line_total = 560 where id = ?", a[1]);
        jdbc.update("update invoice set status = 'VOID', voided_at = '2001-03-08 10:00'::timestamp at time zone "
                + "'Asia/Manila' where id = ?", first);
        long second = invoice(a[0], "2001-03-08 10:00", "500.00", "60.00", "0", null);
        jdbc.update("update invoice set replaced_by_id = ? where id = ?", second, first);

        assertLine(lines(pnl("2001-02")), "cogs", "600.00", "0.00", "600.00");
        Map<String, JsonNode> mar = lines(pnl("2001-03"));
        assertLine(mar, "cogs", "-300.00", "600.00", "300.00");
        assertLine(mar, "sales", "-500.00", "1000.00", "500.00");
    }

    @Test
    void sameMonthIssueVoidReissueCountsOnce() throws Exception {
        long[] a = order("REGULAR", "2", "224.00", "60.00");
        line(a[0], "1", "112.00", null);
        long first = invoice(a[0], "2001-08-05 10:00", "300.00", "36.00", "0", "2001-08-10 09:00");
        long second = invoice(a[0], "2001-08-10 09:00", "300.00", "36.00", "0", null);
        jdbc.update("update invoice set replaced_by_id = ? where id = ?", second, first);

        JsonNode report = pnl("2001-08");
        Map<String, JsonNode> l = lines(report);
        assertThat(l.get("sales").get("thisMonth").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(l.get("cogs").get("thisMonth").decimalValue()).isEqualByComparingTo("120.00");
        assertThat(report.get("warnings").get("missingCostLines").asInt()).isEqualTo(1);
    }

    @Test
    void closedFlagFollowsPeriod() throws Exception {
        assertThat(pnl("2001-06").get("closed").asBoolean()).isFalse();
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-06-01', now())");
        JsonNode report = pnl("2001-06");
        assertThat(report.get("closed").asBoolean()).isTrue();
        assertThat(report.get("warnings").get("monthOpen").asBoolean()).isFalse();
    }

    @Test
    void csvHasHeaderAndRows() throws Exception {
        seedMarch();
        MvcResult r = mvc.perform(get("/api/accounting/reports/pnl.csv?month=2001-03").with(admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"pnl-2001-03.csv\""))
                .andReturn();
        String[] rows = r.getResponse().getContentAsString().split("\r\n");
        assertThat(rows[0]).isEqualTo("Line,This month,Last month,Change,Year to date");
        assertThat(rows[1]).isEqualTo("Sales,1600.00,500.00,1100.00,2100.00");
        assertThat(rows[2]).isEqualTo("Less returns & allowances,400.00,0.00,400.00,400.00");
        assertThat(rows).contains("Gross margin %,26.7,40.0,-13.3,30.6", "Net income before tax,-5400.00,200.00,-5600.00,-5200.00");
        assertThat(rows).hasSize(14);
    }

    @Test
    void salesCannotReadPnl() throws Exception {
        RequestPostProcessor rep = AccountingFixture.as(f.user("rep", Role.SALES), Role.SALES);
        mvc.perform(get("/api/accounting/reports/pnl?month=2001-03").with(rep)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounting/reports/pnl.csv?month=2001-03").with(rep)).andExpect(status().isForbidden());
    }
}
