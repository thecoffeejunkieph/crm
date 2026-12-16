package ph.thecoffeejunkie.crm.insights;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Report SQL over verified payments net of paid refunds (view money_movement) (spec 2026-11-07). Every query shares {@link #FILTER}. */
@Component
class ReportQueries {

    private static final String PAID = "p.cash_amount + p.withholding_amount";
    private static final String FILTER = " from money_movement p join sales_order o on o.id = p.order_id "
            + "where p.at >= :start and p.at < :end";

    /** {@code all}: no rep filter; otherwise only orders credited to {@code repId}, or unassigned when it is null. */
    record RepFilter(boolean all, Long repId) {

        static RepFilter everyone() {
            return new RepFilter(true, null);
        }

        String sql() {
            return all ? "" : repId == null ? " and o.rep_id is null" : " and o.rep_id = :rep";
        }
    }

    record Sum(BigDecimal amount, long payments) {
    }

    record Named(Long id, String name, Sum sum) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    ReportQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Sum total(ReportRange r, RepFilter f) {
        return jdbc.queryForObject("select sum(" + PAID + ") amount, count(distinct p.id) filter (where p.kind = 'PAYMENT') n" + FILTER + f.sql(),
                params(r, f), (rs, i) -> new Sum(rs.getBigDecimal("amount"), rs.getLong("n")));
    }

    /** Paid refunds in range, as a positive amount. */
    BigDecimal refunds(ReportRange r, RepFilter f) {
        return jdbc.queryForObject("select -sum(" + PAID + ")" + FILTER + " and p.kind = 'REFUND'" + f.sql(),
                params(r, f), BigDecimal.class);
    }

    /** Keyed YYYY-MM; months without payments are absent. */
    Map<String, Sum> byMonth(ReportRange r, RepFilter f) {
        Map<String, Sum> out = new HashMap<>();
        jdbc.query("select to_char(p.at at time zone 'Asia/Manila', 'YYYY-MM') ym, sum(" + PAID + ") amount, "
                + "count(distinct p.id) filter (where p.kind = 'PAYMENT') n" + FILTER + f.sql() + " group by 1", params(r, f),
                rs -> {
                    out.put(rs.getString("ym"), new Sum(rs.getBigDecimal("amount"), rs.getLong("n")));
                });
        return out;
    }

    /** Keyed by credited rep; the null key is unassigned money. */
    Map<Long, Sum> byRep(ReportRange r, RepFilter f) {
        Map<Long, Sum> out = new HashMap<>();
        jdbc.query("select o.rep_id, sum(" + PAID + ") amount, count(distinct p.id) filter (where p.kind = 'PAYMENT') n" + FILTER + f.sql()
                + " group by o.rep_id", params(r, f), rs -> {
                    out.put(rs.getObject("rep_id", Long.class), new Sum(rs.getBigDecimal("amount"), rs.getLong("n")));
                });
        return out;
    }

    /** Highest collected first, then name. */
    List<Named> byCustomer(ReportRange r, RepFilter f) {
        return jdbc.query("select c.id, c.display_name, sum(" + PAID + ") amount, count(distinct p.id) filter (where p.kind = 'PAYMENT') n"
                + FILTER.replace(" where ", " join customer c on c.id = o.customer_id where ") + f.sql()
                + " group by c.id, c.display_name order by amount desc, c.display_name", params(r, f),
                (rs, i) -> new Named(rs.getLong("id"), rs.getString("display_name"),
                        new Sum(rs.getBigDecimal("amount"), rs.getLong("n"))));
    }

    /** {@code margin} and {@code costed} cover only lines with a cost; both null when no line has one. */
    record ProductSum(long id, String name, BigDecimal collected, BigDecimal margin, BigDecimal costed,
                      int linesWithoutCost) {
    }

    /** Payments in range on orders with a positive total; the split below divides by that total. */
    private static final String PAID_ORDERS = "with paid as (select o.id oid, o.total, o.shipping_fee, " + PAID + " amt"
            + FILTER + "%s and o.total > 0) ";

    /** Each payment split over its order's lines by {@code line_total / total}. */
    List<ProductSum> byProduct(ReportRange r, RepFilter f) {
        String net = InsightsQueries.NET;
        String costed = "l.unit_cost is not null and " + net + " > 0";
        return jdbc.query(PAID_ORDERS.formatted(f.sql())
                + "select pr.id, pr.name, sum(paid.amt * " + net + " / paid.total) collected, "
                + "sum(paid.amt * (" + net + " - l.unit_cost * l.qty) / paid.total) filter (where " + costed + ") margin, "
                + "sum(paid.amt * " + net + " / paid.total) filter (where " + costed + ") costed, "
                + "count(distinct l.id) filter (where l.unit_cost is null) missing "
                + "from paid join order_line l on l.order_id = paid.oid join product pr on pr.id = l.product_id "
                + "group by pr.id, pr.name", params(r, f),
                (rs, i) -> new ProductSum(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("collected"),
                        rs.getBigDecimal("margin"), rs.getBigDecimal("costed"), rs.getInt("missing")));
    }

    record ProductSold(long id, String name, BigDecimal qty) {
    }

    /** Units on orders confirmed in range, less units on refunds paid in range; same rule as the dashboard. */
    List<ProductSold> soldByProduct(ReportRange r, RepFilter f) {
        return jdbc.query("select pr.id, pr.name, sum(u.qty) qty from ("
                + "select l.product_id pid, l.qty from order_line l join sales_order o on o.id = l.order_id "
                + "and o.status in ('CONFIRMED', 'RELEASED', 'FULFILLED') and o.confirmed_at >= :start and o.confirmed_at < :end"
                + f.sql() + " "
                + "union all select ol.product_id, -rl.qty from refund_line rl join refund r on r.id = rl.refund_id "
                + "and r.status = 'PAID' and r.paid_at >= :start and r.paid_at < :end "
                + "join order_line ol on ol.id = rl.order_line_id join sales_order o on o.id = r.order_id"
                + f.sql() + ") u join product pr on pr.id = u.pid group by pr.id, pr.name",
                params(r, f), (rs, i) -> new ProductSold(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("qty")));
    }

    /** The shipping fee's share of each payment. */
    BigDecimal shipping(ReportRange r, RepFilter f) {
        return jdbc.queryForObject(PAID_ORDERS.formatted(f.sql()) + "select sum(amt * shipping_fee / total) from paid",
                params(r, f), BigDecimal.class);
    }

    private static MapSqlParameterSource params(ReportRange r, RepFilter f) {
        return new MapSqlParameterSource("start", Timestamp.from(r.start()))
                .addValue("end", Timestamp.from(r.end()))
                .addValue("rep", f.repId());
    }
}
