package ph.thecoffeejunkie.crm.sales;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.as;
import static ph.thecoffeejunkie.crm.sales.SalesFixture.line;

/** Admin-only profit of one order, ex-VAT and without shipping (mirrors the insights margin). */
@IntegrationTest
class OrderProfitIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    SalesFixture f;
    long rep;
    long customer;
    long product;

    @BeforeEach
    void seed() {
        f = new SalesFixture(jdbc, mvc);
        rep = f.user("rep", Role.SALES);
        customer = f.customer("acme", rep);
        product = f.product("A", "1120.00", "500.00", "VATABLE");
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    /** 1,120 of VATable goods + 112 shipping: 1,000 + 100 net, 132 VAT, 1,232 total. */
    private long order(String status, String unitCost) throws Exception {
        long o = f.createdOrder(as(rep, Role.SALES), customer, line(product, "1"));
        jdbc.update("update sales_order set status = ?, vatable_sales = 1100, vat = 132, shipping_fee = 112, "
                + "total = 1232 where id = ?", status, o);
        jdbc.update("update order_line set line_total = 1120, net_total = null, unit_cost = ?::numeric where order_id = ?",
                unitCost, o);
        return o;
    }

    private ResultActions profit(long order, long user, Role role) throws Exception {
        return mvc.perform(get("/api/orders/" + order + "/profit").with(as(user, role)));
    }

    private ResultActions asAdmin(long order) throws Exception {
        return profit(order, f.user("boss", Role.ADMIN), Role.ADMIN);
    }

    @Test
    void confirmedOrderProfitIsExVatWithoutShipping() throws Exception {
        asAdmin(order("CONFIRMED", "600.00")).andExpect(status().isOk())
                .andExpect(jsonPath("$.sales").value(1000.00)).andExpect(jsonPath("$.cost").value(600.00))
                .andExpect(jsonPath("$.profit").value(400.00)).andExpect(jsonPath("$.marginPct").value(40.00))
                .andExpect(jsonPath("$.linesWithoutCost").value(0)).andExpect(jsonPath("$.estimate").value(false));
    }

    @Test
    void uncostedLineCountsInSalesNotProfit() throws Exception {
        long o = order("CONFIRMED", "600.00");
        long other = f.product("B", "100.00", null, "VATABLE");
        // second line: 1,120 -> order is now 2,240 goods; keep totals consistent so each line nets 1,000
        jdbc.update("insert into order_line (order_id, position, product_id, description, unit, qty, unit_price, "
                + "discount_pct, tax_class, line_total) select ?, 2, ?, 'B', 'PC', 1, 1120, 0, 'VATABLE', 1120",
                o, other);
        jdbc.update("update sales_order set vatable_sales = 2200, vat = 264, total = 2464 where id = ?", o);
        asAdmin(o).andExpect(jsonPath("$.sales").value(2000.00)).andExpect(jsonPath("$.cost").value(600.00))
                .andExpect(jsonPath("$.profit").value(400.00)).andExpect(jsonPath("$.marginPct").value(40.00))
                .andExpect(jsonPath("$.linesWithoutCost").value(1));
    }

    @Test
    void draftUsesCatalogCostAsEstimate() throws Exception {
        asAdmin(order("DRAFT", null)).andExpect(jsonPath("$.cost").value(500.00))
                .andExpect(jsonPath("$.profit").value(500.00)).andExpect(jsonPath("$.estimate").value(true))
                .andExpect(jsonPath("$.linesWithoutCost").value(0));
    }

    @Test
    void profitOfShippingOnlyOrderIsZero() throws Exception {
        long o = order("CONFIRMED", "600.00");
        jdbc.update("delete from order_line where order_id = ?", o);
        jdbc.update("update sales_order set vatable_sales = 100, vat = 12, shipping_fee = 112, total = 112 where id = ?", o);
        asAdmin(o).andExpect(status().isOk()).andExpect(jsonPath("$.sales").value(0.00))
                .andExpect(jsonPath("$.cost").value(0.00)).andExpect(jsonPath("$.profit").value(0.00))
                .andExpect(jsonPath("$.marginPct").doesNotExist());
    }

    @Test
    void repGets403() throws Exception {
        profit(order("CONFIRMED", "600.00"), rep, Role.SALES).andExpect(status().isForbidden());
    }
}
