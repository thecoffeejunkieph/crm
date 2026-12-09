package ph.thecoffeejunkie.crm.accounting;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The P&L, computed on read (spec 2026-11-30-accounting, "P&L"). Amounts are VAT-exclusive; invoice dates are Manila
 * dates. Voids count in the month they happen, against the month of the original.
 */
@Component
class ProfitAndLossQueries {

    private static final String IN_RANGE = "(%s at time zone 'Asia/Manila')::date between :from and :to";
    /**
     * Invoices issued in the range (+1, any status) and invoices voided in it (−1). Cost is the one frozen on the
     * invoice at issue: a later revision of the order's lines never moves an earlier month.
     */
    private static final String SIGNED_INVOICES = "with inv as (select vatable_sales + vat_exempt_sales "
            + "+ zero_rated_sales sales, coalesce(cogs_amount, 0) cogs, 1 sign from invoice where "
            + IN_RANGE.formatted("issued_at") + " union all select vatable_sales + vat_exempt_sales + zero_rated_sales, "
            + "coalesce(cogs_amount, 0), -1 from invoice where status = 'VOID' and " + IN_RANGE.formatted("voided_at")
            + ") ";
    /** Only refunds citing an invoice touch the P&L; the rest are cash only. */
    private static final String MONEY_REFUNDS = " from refund r join invoice i on i.id = r.invoice_id "
            + "where r.kind = 'MONEY_ONLY' and r.status = 'PAID' and r.paid_on between :from and :to";
    private static final String GOODS_REFUND_LINES = " from refund r join invoice i on i.id = r.invoice_id "
            + "join refund_line rl on rl.refund_id = r.id join order_line l on l.id = rl.order_line_id "
            + "where r.kind = 'GOODS_RETURN' and r.status = 'PAID' and r.paid_on between :from and :to";
    private static final String EX_VAT = "case when %s = 'VATABLE' and i.vat > 0 then round(%s / 1.12, 2) else %s end";

    private final NamedParameterJdbcTemplate jdbc;
    private final Periods periods;
    private final AuditLog audit;

    ProfitAndLossQueries(NamedParameterJdbcTemplate jdbc, Periods periods, AuditLog audit) {
        this.jdbc = jdbc;
        this.periods = periods;
        this.audit = audit;
    }

    @Transactional
    String csv(YearMonth m) {
        List<List<?>> rows = report(m).lines().stream()
                .<List<?>>map(l -> Arrays.asList(l.label(), l.thisMonth(), l.lastMonth(), l.change(), l.ytd()))
                .toList();
        audit.record(AuditAction.EXPORTED, "REPORT", null, "Exported profit and loss for " + m, null);
        return Csv.write(List.of("Line", "This month", "Last month", "Change", "Year to date"), rows);
    }

    @Transactional(readOnly = true)
    ProfitAndLoss report(YearMonth m) {
        YearMonth prev = m.minusMonths(1);
        Map<String, BigDecimal> cur = forRange(m.atDay(1), m.atEndOfMonth());
        Map<String, BigDecimal> last = forRange(prev.atDay(1), prev.atEndOfMonth());
        Map<String, BigDecimal> ytd = forRange(LocalDate.of(m.getYear(), 1, 1), m.atEndOfMonth());
        List<Map<String, BigDecimal>> cols = List.of(cur, last, ytd);
        Map<Long, String> names = new HashMap<>();
        jdbc.query("select id, name from expense_category", rs -> {
            names.put(rs.getLong("id"), rs.getString("name"));
        });

        List<PnlLine> lines = new ArrayList<>();
        lines.add(line("sales", "Sales", "revenue", cols));
        lines.add(line("returns", "Less returns & allowances", "revenue", cols));
        lines.add(line("net_revenue", "Net revenue", "revenue", cols));
        lines.add(line("cogs", "Cost of goods sold", "cost_of_sales", cols));
        categories("cos:", "cost_of_sales", cols, names, lines);
        lines.add(line("gross_profit", "Gross profit", "gross_profit", cols));
        BigDecimal[] margin = cols.stream().map(c -> pct(c.get("gross_profit"), c.get("net_revenue")))
                .toArray(BigDecimal[]::new);
        lines.add(new PnlLine("gross_margin_pct", "Gross margin %", "gross_profit", margin[0], margin[1],
                margin[0] == null || margin[1] == null ? null : margin[0].subtract(margin[1]), margin[2]));
        categories("opex:", "operating_expenses", cols, names, lines);
        lines.add(line("advertising", "Advertising", "operating_expenses", cols));
        lines.add(line("operating_income", "Operating income", "operating_income", cols));
        lines.add(line("other_income", "Other income", "other", cols));
        categories("other:", "other", cols, names, lines);
        lines.add(line("net_income", "Net income before tax", "net_income", cols));

        MapSqlParameterSource month = range(m.atDay(1), m.atEndOfMonth());
        // An invoice issued and voided in the same month cancels out, so its uncosted lines are not counted.
        int missingCost = jdbc.queryForObject("select coalesce(sum(missing_cost_lines), 0) from invoice where "
                + IN_RANGE.formatted("issued_at") + " and not (status = 'VOID' and "
                + IN_RANGE.formatted("voided_at") + ")", month, Integer.class);
        int pending = jdbc.queryForObject("select count(*) from expense where status = 'PENDING' "
                + "and spent_on between :from and :to", month, Integer.class);
        boolean closed = periods.isClosed(m);
        return new ProfitAndLoss(m, closed, lines, new ProfitAndLoss.Warnings(missingCost, pending, !closed));
    }

    /**
     * One column: every fixed line key, plus {@code cos:/opex:/other:<categoryId>} for categories with a non-zero
     * amount in the range.
     */
    Map<String, BigDecimal> forRange(LocalDate from, LocalDate toInclusive) {
        MapSqlParameterSource p = range(from, toInclusive);
        Map<String, BigDecimal> out = new HashMap<>();
        jdbc.query(SIGNED_INVOICES + "select "
                + "(select coalesce(sum(sign * sales), 0) from inv) sales, "
                + "(select coalesce(sum(sign * cogs), 0) from inv) cogs, "
                + "(select coalesce(sum(" + EX_VAT.formatted("r.memo_tax_class", "r.amount", "r.amount") + "), 0)"
                + MONEY_REFUNDS + ") money_returns, "
                + "(select coalesce(sum(" + EX_VAT.formatted("l.tax_class", "rl.amount", "rl.amount") + "), 0)"
                + GOODS_REFUND_LINES + ") goods_returns, "
                + "(select coalesce(sum(l.unit_cost * rl.qty), 0)" + GOODS_REFUND_LINES
                + " and rl.disposition = 'RESTOCK') restocked, "
                + "(select coalesce(sum(amount), 0) from ad_spend where month between :from and :to) advertising, "
                + "(select coalesce(sum(amount), 0) from owner_entry where kind = 'OTHER_INCOME' "
                + "and entry_date between :from and :to) "
                + "- (select coalesce(sum(amount), 0) from owner_entry where kind = 'OTHER_INCOME' "
                + "and voided_on between :from and :to) other_income", p, rs -> {
                    out.put("sales", money(rs.getBigDecimal("sales")));
                    out.put("returns", money(rs.getBigDecimal("money_returns").add(rs.getBigDecimal("goods_returns"))));
                    out.put("cogs", money(rs.getBigDecimal("cogs").subtract(rs.getBigDecimal("restocked"))));
                    out.put("advertising", money(rs.getBigDecimal("advertising")));
                    out.put("other_income", money(rs.getBigDecimal("other_income")));
                });
        // Approved expenses on their date; a void (only APPROVED can be voided) reverses in its own month.
        Map<String, BigDecimal> sections = new HashMap<>(Map.of("cos:", BigDecimal.ZERO, "opex:", BigDecimal.ZERO,
                "other:", BigDecimal.ZERO));
        jdbc.query("select c.id, c.section, sum(x.net) net from (select category_id, net_amount net from expense "
                + "where status in ('APPROVED', 'VOID') and spent_on between :from and :to union all "
                + "select category_id, -net_amount from expense where status = 'VOID' and voided_on between :from and :to) x "
                + "join expense_category c on c.id = x.category_id "
                + "where c.section in ('COST_OF_SALES', 'OPERATING', 'OTHER') group by c.id, c.section "
                + "having sum(x.net) <> 0", p, rs -> {
                    String prefix = switch (rs.getString("section")) {
                        case "COST_OF_SALES" -> "cos:";
                        case "OPERATING" -> "opex:";
                        default -> "other:";
                    };
                    BigDecimal net = money(rs.getBigDecimal("net"));
                    out.put(prefix + rs.getLong("id"), net);
                    sections.merge(prefix, net, BigDecimal::add);
                });
        BigDecimal netRevenue = out.get("sales").subtract(out.get("returns"));
        BigDecimal grossProfit = netRevenue.subtract(out.get("cogs")).subtract(sections.get("cos:"));
        BigDecimal operating = grossProfit.subtract(sections.get("opex:")).subtract(out.get("advertising"));
        out.put("net_revenue", netRevenue);
        out.put("gross_profit", grossProfit);
        out.put("operating_income", operating);
        out.put("net_income", operating.add(out.get("other_income")).subtract(sections.get("other:")));
        return out;
    }

    private static PnlLine line(String key, String label, String group, List<Map<String, BigDecimal>> cols) {
        BigDecimal cur = cols.get(0).getOrDefault(key, BigDecimal.ZERO.setScale(2));
        BigDecimal last = cols.get(1).getOrDefault(key, BigDecimal.ZERO.setScale(2));
        return new PnlLine(key, label, group, cur, last, cur.subtract(last),
                cols.get(2).getOrDefault(key, BigDecimal.ZERO.setScale(2)));
    }

    /** One line per category (any column non-zero), by name. */
    private static void categories(String prefix, String group, List<Map<String, BigDecimal>> cols,
                                   Map<Long, String> names, List<PnlLine> lines) {
        TreeSet<Long> ids = new TreeSet<>(Comparator.comparing((Long id) -> names.get(id)).thenComparing(id -> id));
        cols.forEach(c -> c.keySet().stream().filter(k -> k.startsWith(prefix))
                .forEach(k -> ids.add(Long.valueOf(k.substring(prefix.length())))));
        ids.forEach(id -> lines.add(line(prefix + id, names.get(id), group, cols)));
    }

    private static BigDecimal pct(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null
                : part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static MapSqlParameterSource range(LocalDate from, LocalDate to) {
        return new MapSqlParameterSource("from", from).addValue("to", to);
    }
}
