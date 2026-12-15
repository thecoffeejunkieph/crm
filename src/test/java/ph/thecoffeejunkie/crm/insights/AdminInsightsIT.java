package ph.thecoffeejunkie.crm.insights;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.sql.Timestamp;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.insights.InsightsFixture.as;
import static ph.thecoffeejunkie.crm.insights.InsightsFixture.at;

/**
 * Company-wide figures: money is asserted on a quiet month (20 months back) no other test writes to; live counts
 * (operations) as before/after deltas.
 */
@IntegrationTest
class AdminInsightsIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CacheManager caches;

    InsightsFixture f;
    long admin;
    long repA;
    long repB;
    long custA;
    long custNone;
    final YearMonth q = YearMonth.now(InsightsMonth.MANILA).minusMonths(20);

    @BeforeEach
    void seed() {
        caches.getCache("insights").invalidate();
        f = new InsightsFixture(jdbc, mvc);
        admin = f.user("adm", Role.ADMIN);
        repA = f.user("repa", Role.SALES);
        repB = f.user("repb", Role.SALES);
        custA = f.customer("acme", repA);
        custNone = f.customer("walkin", null);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    private ResultActions adminView(YearMonth m) throws Exception {
        caches.getCache("insights").invalidate();
        return mvc.perform(get("/api/insights/admin").param("month", m.toString()).with(as(admin, Role.ADMIN)));
    }

    private static String rep(long id) {
        return "$.reps[?(@.repId == " + id + ")]";
    }

    /** Verified payments in q: 1000 for rep A, 500 unassigned; 300 in the month before. */
    private void payments() {
        long a = f.order(custA, repA, "FULFILLED", "5000.00", "0.00", null);
        long none = f.order(custNone, null, "FULFILLED", "5000.00", "0.00", null);
        f.payment(a, "VERIFIED", "1000.00", "0.00", at(q, 30));
        f.payment(none, "VERIFIED", "500.00", "0.00", at(q, 30));
        f.payment(a, "VERIFIED", "300.00", "0.00", at(q.minusMonths(1), 30));
    }

    @Test
    void companyCollectedAndPrevMonth() throws Exception {
        payments();
        adminView(q).andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(q.toString()))
                .andExpect(jsonPath("$.collected").value(1500.00))
                .andExpect(jsonPath("$.collectedPrev").value(300.00));
    }

    @Test
    void yearViewSumsTheYearWithoutTargets() throws Exception {
        payments();
        jdbc.update("insert into sales_target (rep_id, month, target_amount, commission_pct, updated_by) "
                + "values (?, ?, 1000, 2, ?)", repA, q.atDay(1), admin);
        caches.getCache("insights").invalidate();
        double year = q.getYear() == q.minusMonths(1).getYear() ? 1800.0 : 1500.0;
        mvc.perform(get("/api/insights/admin").param("period", "year").param("date", q.atDay(1).toString())
                        .with(as(admin, Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("year"))
                .andExpect(jsonPath("$.from").value(q.getYear() + "-01-01"))
                .andExpect(jsonPath("$.collected").value(year))
                .andExpect(jsonPath(rep(repA) + ".target").value(contains((Object) null)));
    }

    @Test
    void adminCreditsUnassignedOrderToRep() throws Exception {
        long none = f.order(custNone, null, "FULFILLED", "5000.00", "0.00", null);
        f.payment(none, "VERIFIED", "500.00", "0.00", at(q, 30));
        mvc.perform(put("/api/orders/" + none + "/rep").contentType(MediaType.APPLICATION_JSON)
                .content("{\"repId\":" + repA + "}").with(ph.thecoffeejunkie.crm.CsrfSupport.csrf(mvc)).with(as(admin, Role.ADMIN))).andExpect(status().isOk());
        adminView(q).andExpect(jsonPath(rep(repA) + ".collected").value(contains(500.0)))
                .andExpect(jsonPath("$.reps[?(@.repId == null)]").isEmpty());
        mvc.perform(put("/api/orders/" + none + "/rep").contentType(MediaType.APPLICATION_JSON)
                .content("{\"repId\":" + repB + "}").with(ph.thecoffeejunkie.crm.CsrfSupport.csrf(mvc)).with(as(admin, Role.ADMIN))).andExpect(status().isUnprocessableContent());
    }

    @Test
    void repsTableIncludesUnassignedAndZeroReps() throws Exception {
        payments();
        jdbc.update("insert into sales_target (rep_id, month, target_amount, commission_pct, updated_by) "
                + "values (?, ?, 1000, 2, ?)", repA, q.atDay(1), admin);
        adminView(q)
                .andExpect(jsonPath(rep(repA) + ".collected").value(contains(1000.0)))
                .andExpect(jsonPath(rep(repA) + ".target").value(contains(1000.0)))
                .andExpect(jsonPath(rep(repA) + ".commission").value(contains(20.0)))
                .andExpect(jsonPath(rep(repA) + ".targetHit").value(contains(true)))
                .andExpect(jsonPath(rep(repA) + ".progressPct").value(contains(100)))
                .andExpect(jsonPath(rep(repB) + ".collected").value(contains(0.0)))
                .andExpect(jsonPath(rep(repB) + ".target").value(contains((Object) null)))
                .andExpect(jsonPath("$.reps[?(@.repId == null)].name").value(contains("Unassigned")))
                .andExpect(jsonPath("$.reps[?(@.repId == null)].collected").value(contains(500.0)));
    }

    @Test
    void departedRepStillListedForPastMonth() throws Exception {
        payments();
        jdbc.update("update app_user set archived_at = now() where id = ?", repA);
        adminView(q).andExpect(jsonPath(rep(repA) + ".collected").value(contains(1000.0)))
                .andExpect(jsonPath(rep(repA) + ".name").value(contains(f.tag + "repa U")));
    }

    @Test
    void marginSkipsLinesWithoutCost() throws Exception {
        long o = f.order(custA, repA, "FULFILLED", "1500.00", "0.00", null);
        f.line(o, f.product("costed", "600.00"), "1", "1000.00", "600.00");
        f.line(o, f.product("uncosted", null), "1", "500.00", null);
        f.invoice(o, "ISSUED", at(q, 30), "1500.00");
        confirmedIn(o);
        adminView(q).andExpect(jsonPath("$.margin.amount").value(400.00))
                .andExpect(jsonPath("$.margin.pct").value(40.00))
                .andExpect(jsonPath("$.margin.linesWithoutCost").value(1))
                .andExpect(jsonPath("$.invoiced").value(1500.00));
    }

    @Test
    void marginIgnoresUnbilledOrders() throws Exception {
        for (String status : new String[] {"DRAFT", "CANCELLED"}) {
            long o = f.order(custA, repA, status, "1000.00", "0.00", null);
            f.line(o, f.product("v" + status, "100.00"), "1", "1000.00", "100.00");
            confirmedIn(o);
        }
        adminView(q).andExpect(jsonPath("$.margin.amount").value(0.00))
                .andExpect(jsonPath("$.margin.pct").isEmpty())
                .andExpect(jsonPath("$.margin.linesWithoutCost").value(0));
    }

    @Test
    void trendHasSalesAndProfitPerDay() throws Exception {
        long o = f.order(custA, repA, "FULFILLED", "1500.00", "0.00", null);
        f.line(o, f.product("costed", "600.00"), "1", "1000.00", "600.00");
        f.line(o, f.product("uncosted", null), "1", "500.00", null);
        confirmedIn(o);
        adminView(q).andExpect(jsonPath("$.trend.length()").value(q.lengthOfMonth()))
                .andExpect(jsonPath("$.trend[1].bucket").value(q.atDay(2) + "T00:00:00"))
                .andExpect(jsonPath("$.trend[1].sales").value(1500.00))
                .andExpect(jsonPath("$.trend[1].profit").value(400.00))
                .andExpect(jsonPath("$.trend[0].sales").value(0.00))
                .andExpect(jsonPath("$.collectedSpark.length()").value(q.lengthOfMonth()));
        caches.getCache("insights").invalidate();
        mvc.perform(get("/api/insights/admin").param("period", "year").param("date", q.atDay(1).toString())
                        .with(as(admin, Role.ADMIN)))
                .andExpect(jsonPath("$.trend.length()").value(12))
                .andExpect(jsonPath("$.trend[" + (q.getMonthValue() - 1) + "].sales").value(1500.00))
                .andExpect(jsonPath("$.trend[" + (q.getMonthValue() - 1) + "].profit").value(400.00));
    }

    private static Timestamp manila(java.time.LocalDate d, int h, int min) {
        return Timestamp.from(java.time.OffsetDateTime.of(d, java.time.LocalTime.of(h, min), java.time.ZoneOffset.ofHours(8)).toInstant());
    }

    private ResultActions dayView(java.time.LocalDate d) throws Exception {
        caches.getCache("insights").invalidate();
        return mvc.perform(get("/api/insights/admin").param("period", "day").param("date", d.toString())
                .with(as(admin, Role.ADMIN)));
    }

    @Test
    void dayTrendBucketsByManilaHour() throws Exception {
        java.time.LocalDate d = q.atDay(5);
        long morning = f.order(custA, repA, "FULFILLED", "1000.00", "0.00", null);
        f.line(morning, f.product("am", "600.00"), "1", "1000.00", "600.00");
        f.set(morning, "confirmed_at", manila(d, 9, 15));
        long night = f.order(custA, repA, "FULFILLED", "1000.00", "0.00", null);
        f.line(night, f.product("pm", "500.00"), "1", "800.00", "500.00");
        f.line(night, f.product("pmnocost", null), "1", "200.00", null);
        f.set(night, "confirmed_at", manila(d, 23, 30));
        dayView(d).andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("day"))
                .andExpect(jsonPath("$.trend.length()").value(24))
                .andExpect(jsonPath("$.trend[9].bucket").value(d + "T09:00:00"))
                .andExpect(jsonPath("$.trend[9].sales").value(1000.00))
                .andExpect(jsonPath("$.trend[9].profit").value(400.00))
                .andExpect(jsonPath("$.trend[23].sales").value(1000.00))
                .andExpect(jsonPath("$.trend[23].profit").value(300.00))
                .andExpect(jsonPath("$.trend[0].sales").value(0.00))
                .andExpect(jsonPath("$.trend[0].profit").value(0.00))
                .andExpect(jsonPath("$.collectedSpark.length()").value(24));
    }

    @Test
    void dayComparesWithYesterday() throws Exception {
        java.time.LocalDate d = q.atDay(5);
        long o = f.order(custA, repA, "FULFILLED", "5000.00", "0.00", null);
        f.payment(o, "VERIFIED", "700.00", "0.00", manila(d, 10, 0).toInstant());
        f.payment(o, "VERIFIED", "200.00", "0.00", manila(d.minusDays(1), 10, 0).toInstant());
        dayView(d).andExpect(jsonPath("$.collected").value(700.00))
                .andExpect(jsonPath("$.collectedPrev").value(200.00))
                .andExpect(jsonPath("$.collectedSpark[10]").value(700.00));
    }

    @Test
    void topProductsByRevenue() throws Exception {
        long o = f.order(custA, repA, "FULFILLED", "3000.00", "0.00", null);
        long small = f.product("small", "50.00");
        long big = f.product("big", "1500.00");
        f.line(o, small, "1", "100.00", "50.00");
        f.line(o, big, "2", "2900.00", "1000.00");
        confirmedIn(o); // no invoice yet: still counted, like Collected
        adminView(q).andExpect(jsonPath("$.topProducts[0].productId").value(big))
                .andExpect(jsonPath("$.topProducts[0].revenue").value(2900.00))
                .andExpect(jsonPath("$.topProducts[0].margin").value(900.00))
                .andExpect(jsonPath("$.topProducts[0].qty").value(2))
                .andExpect(jsonPath("$.topProducts[1].productId").value(small))
                .andExpect(jsonPath("$.topProducts[1].margin").value(50.00));
    }

    @Test
    void topListsReturnUpToTwenty() throws Exception {
        long o = f.order(custA, repA, "FULFILLED", "2100.00", "0.00", null);
        for (int i = 0; i < 21; i++) {
            f.line(o, f.product("p" + i, "10.00"), "1", "100.00", "10.00");
            long c = f.customer("c" + i, repA);
            f.payment(f.order(c, repA, "FULFILLED", "500.00", "0.00", null), "VERIFIED", "100.00", "0.00", at(q, 30));
        }
        confirmedIn(o);
        adminView(q).andExpect(jsonPath("$.topProducts.length()").value(20))
                .andExpect(jsonPath("$.topCustomers.length()").value(20));
    }

    @Test
    void topProductsSubtractReturnedLine() throws Exception {
        long o = f.order(custA, repA, "FULFILLED", "3000.00", "0.00", null);
        long small = f.product("small", "50.00");
        long big = f.product("big", "1500.00");
        f.line(o, small, "1", "100.00", "50.00");
        long bigLine = f.line(o, big, "2", "2900.00", "1000.00");
        confirmedIn(o);
        f.refundLine(f.refund(o, "1450.00", at(q, 40)), bigLine, "1450.00");
        adminView(q).andExpect(jsonPath("$.topProducts[0].productId").value(big))
                .andExpect(jsonPath("$.topProducts[0].revenue").value(1450.00))
                .andExpect(jsonPath("$.topProducts[0].qty").value(1))
                .andExpect(jsonPath("$.topProducts[1].revenue").value(100.00));
    }

    @Test
    void marginIsExVatAndWithoutShipping() throws Exception {
        // 1,120 of VATable goods + 112 shipping: 1,000 + 100 net, 132 VAT, 1,232 total.
        long o = f.order(custA, repA, "CONFIRMED", "1232.00", "0.00", null);
        f.set(o, "vat_exempt_sales", java.math.BigDecimal.ZERO);
        f.set(o, "vatable_sales", new java.math.BigDecimal("1100.00"));
        f.set(o, "vat", new java.math.BigDecimal("132.00"));
        f.set(o, "shipping_fee", new java.math.BigDecimal("112.00"));
        f.line(o, f.product("vat", "600.00"), "1", "1120.00", "600.00");
        confirmedIn(o);
        adminView(q).andExpect(jsonPath("$.margin.amount").value(400.00))
                .andExpect(jsonPath("$.topProducts[0].revenue").value(1000.00));
    }

    private void confirmedIn(long orderId) {
        f.set(orderId, "confirmed_at", Timestamp.from(at(q, 30)));
    }

    @Test
    void operationsCountsAreDeltas() throws Exception {
        YearMonth now = YearMonth.now(InsightsMonth.MANILA);
        String before = adminView(now).andReturn().getResponse().getContentAsString();
        long wh = f.defaultWarehouse();
        long other = f.warehouse("W2");
        long o = f.order(custA, repA, "RELEASED", "100.00", "0.00", null);
        f.delivery(o, wh, "PICKING", null);
        f.transfer(wh, other, "DISPATCHED");
        f.adjustment(wh, f.product("adj", "1.00"), "PENDING_APPROVAL");
        String after = adminView(now).andReturn().getResponse().getContentAsString();
        for (String k : new String[]{"deliveriesPicking", "transfersInTransit", "adjustmentsPendingApproval"}) {
            int b = JsonPath.read(before, "$.operations." + k);
            int a = JsonPath.read(after, "$.operations." + k);
            assertThat(a - b).as(k).isEqualTo(1);
        }
    }

    @Test
    void noCostLeaksOutsideAdmin() throws Exception {
        adminView(q).andExpect(status().isOk());
        mvc.perform(get("/api/insights/admin").with(as(repA, Role.SALES))).andExpect(status().isForbidden());
        long wh = f.user("wh", Role.WAREHOUSE);
        mvc.perform(get("/api/insights/admin").with(as(wh, Role.WAREHOUSE))).andExpect(status().isForbidden());
    }
}
