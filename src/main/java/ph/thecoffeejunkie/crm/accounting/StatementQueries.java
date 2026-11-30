package ph.thecoffeejunkie.crm.accounting;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Ledger sums behind balances and statements. {@code accountId == null} means Unassigned. */
@Component
class StatementQueries {

    private static final String SIGNED = "case direction when 'IN' then amount else -amount end";
    private static final String OWNER = "(account_id = cast(:id as bigint) or (cast(:id as bigint) is null and account_id is null))";

    private final NamedParameterJdbcTemplate jdbc;

    StatementQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Sum of signed movements of the account dated in [from, to]; null bounds are open. */
    BigDecimal net(Long accountId, LocalDate from, LocalDate to) {
        return jdbc.queryForObject("select coalesce(sum(" + SIGNED + "), 0) from cash_movement where " + OWNER
                + " and (cast(:from as date) is null or occurred_on >= :from)"
                + " and (cast(:to as date) is null or occurred_on <= :to)",
                new MapSqlParameterSource("id", accountId).addValue("from", from).addValue("to", to),
                BigDecimal.class);
    }

    /** Lines in [from, to] ordered by date then id, with the running balance starting at {@code opening}. */
    List<StatementLine> lines(Long accountId, LocalDate from, LocalDate to, BigDecimal opening) {
        List<StatementLine> raw = jdbc.query("select id, occurred_on, description, source_type, source_id, direction, "
                + "amount from cash_movement where " + OWNER + " and occurred_on between :from and :to "
                + "order by occurred_on, id", new MapSqlParameterSource("id", accountId).addValue("from", from)
                .addValue("to", to), (rs, i) -> {
                    boolean in = "IN".equals(rs.getString("direction"));
                    BigDecimal amt = rs.getBigDecimal("amount");
                    return new StatementLine(rs.getLong("id"), rs.getObject("occurred_on", LocalDate.class),
                            rs.getString("description"), SourceType.valueOf(rs.getString("source_type")),
                            rs.getLong("source_id"), in ? amt : BigDecimal.ZERO, in ? BigDecimal.ZERO : amt, null);
                });
        List<StatementLine> out = new ArrayList<>();
        BigDecimal running = opening;
        for (StatementLine l : raw) {
            running = running.add(l.in()).subtract(l.out());
            out.add(new StatementLine(l.movementId(), l.date(), l.description(), l.sourceType(), l.sourceId(),
                    l.in(), l.out(), running));
        }
        return out;
    }
}
