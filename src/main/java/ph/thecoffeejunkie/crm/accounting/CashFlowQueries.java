package ph.thecoffeejunkie.crm.accounting;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The direct-method cash flow, computed on read from {@code cash_movement} (spec "Cash flow"). An account's opening
 * balance counts only when its opening date is before {@code from}.
 */
@Component
class CashFlowQueries {

    private static final String SIGNED = "case m.direction when 'IN' then m.amount else -m.amount end";
    private static final String IN_RANGE = "m.occurred_on between :from and :to";
    private static final String SUM = "coalesce(sum(m.amount) filter (where m.direction = '%s' and m.activity %s "
            + "'TRANSFER' and " + IN_RANGE + "), 0.00) ";
    /** Every account plus a synthetic Unassigned one (null id), each with its movements up to {@code to}. */
    private static final String ACCOUNTS = "select a.id, a.name, a.archived_at is not null archived, "
            + "(case when a.opening_date < :from then a.opening_balance else 0.00 end) "
            + "+ coalesce(sum(" + SIGNED + ") filter (where m.occurred_on < :from), 0.00) opening, "
            + SUM.formatted("IN", "<>") + "in_, " + SUM.formatted("OUT", "<>") + "out_, "
            + SUM.formatted("IN", "=") + "tin, " + SUM.formatted("OUT", "=") + "tout "
            + "from (select id, name, archived_at, opening_balance, opening_date from cash_account union all "
            + "select null, 'Unassigned', null, 0.00, date '1900-01-01') a "
            + "left join cash_movement m on m.account_id is not distinct from a.id and m.occurred_on <= :to "
            + "group by a.id, a.name, a.archived_at, a.opening_balance, a.opening_date order by a.id nulls last";

    private final NamedParameterJdbcTemplate jdbc;
    private final Periods periods;
    private final AuditLog audit;

    CashFlowQueries(NamedParameterJdbcTemplate jdbc, Periods periods, AuditLog audit) {
        this.jdbc = jdbc;
        this.periods = periods;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    CashFlow report(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw Periods.invalid("to", "The end date must not be before the start date.");
        }
        MapSqlParameterSource p = new MapSqlParameterSource("from", from).addValue("to", to);
        List<AccountFlow> accounts = new ArrayList<>();
        BigDecimal opening = BigDecimal.ZERO;
        for (AccountFlow a : jdbc.query(ACCOUNTS, p, (rs, i) -> {
            BigDecimal o = rs.getBigDecimal("opening");
            BigDecimal in = rs.getBigDecimal("in_");
            BigDecimal out = rs.getBigDecimal("out_");
            BigDecimal tin = rs.getBigDecimal("tin");
            BigDecimal tout = rs.getBigDecimal("tout");
            return new AccountFlow(rs.getObject("id", Long.class), rs.getString("name"), rs.getBoolean("archived"), o,
                    in, out, tin, tout, o.add(in).subtract(out).add(tin).subtract(tout));
        })) {
            opening = opening.add(a.opening());
            // Active accounts always show; archived ones and Unassigned only when they hold or moved anything.
            boolean active = a.accountId() != null && !a.archived();
            if (active || a.opening().signum() != 0 || a.in().signum() != 0 || a.out().signum() != 0
                    || a.transfersIn().signum() != 0 || a.transfersOut().signum() != 0) {
                accounts.add(a);
            }
        }
        List<CashFlowRow> operating = new ArrayList<>();
        List<CashFlowRow> investing = new ArrayList<>();
        List<CashFlowRow> financing = new ArrayList<>();
        BigDecimal net = BigDecimal.ZERO;
        for (var r : jdbc.queryForList("select m.activity, m.line, sum(" + SIGNED + ") amount from cash_movement m "
                + "where " + IN_RANGE + " and m.activity <> 'TRANSFER' group by m.activity, m.line", p)) {
            CashLine line = CashLine.valueOf((String) r.get("line"));
            BigDecimal amount = (BigDecimal) r.get("amount");
            net = net.add(amount);
            CashFlowRow row = new CashFlowRow(line, label(line), amount);
            switch (Activity.valueOf((String) r.get("activity"))) {
                case OPERATING -> operating.add(row);
                case INVESTING -> investing.add(row);
                default -> financing.add(row);
            }
        }
        for (List<CashFlowRow> s : List.of(operating, investing, financing)) {
            s.sort(Comparator.comparing(CashFlowRow::line));
        }
        boolean closed = true;
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            closed &= periods.isClosed(m);
        }
        return new CashFlow(from, to, closed, opening, operating, investing, financing, net, opening.add(net), accounts);
    }

    @Transactional
    String csv(LocalDate from, LocalDate to) {
        CashFlow cf = report(from, to);
        List<List<?>> rows = new ArrayList<>();
        rows.add(List.of("Opening cash", "", cf.opening()));
        section("Operating", cf.operating(), rows);
        section("Investing", cf.investing(), rows);
        section("Financing", cf.financing(), rows);
        rows.add(List.of("Net change in cash", "", cf.netChange()));
        rows.add(List.of("Closing cash", "", cf.closing()));
        List<List<?>> accounts = cf.accounts().stream().<List<?>>map(a -> Arrays.asList(a.name(),
                a.archived() ? "Archived" : "", a.opening(), a.in(), a.out(), a.transfersIn(), a.transfersOut(),
                a.closing())).toList();
        audit.record(AuditAction.EXPORTED, "REPORT", null, "Exported cash flow " + from + " to " + to, null);
        return Csv.write(List.of("Section", "Line", "Amount"), rows) + "\r\n"
                + Csv.write(List.of("Account", "Status", "Opening", "In", "Out", "Transfers in", "Transfers out",
                "Closing"), accounts);
    }

    private static void section(String name, List<CashFlowRow> src, List<List<?>> rows) {
        src.forEach(r -> rows.add(List.of(name, r.label(), r.amount())));
    }

    private static String label(CashLine l) {
        String s = l.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
