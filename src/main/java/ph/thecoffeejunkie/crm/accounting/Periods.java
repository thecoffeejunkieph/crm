package ph.thecoffeejunkie.crm.accounting;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.Scope;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

/** Month close: a closed month refuses new postings dated in it. Close is ADMIN or ACCOUNTANT, reopen ADMIN only. */
@Service
class Periods {

    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final AccountingPeriodRepository periods;
    private final AuditLog audit;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    Periods(AccountingPeriodRepository periods, AuditLog audit, JdbcTemplate jdbc, Clock clock) {
        this.clock = clock;
        this.periods = periods;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    static DomainException invalid(String field, String message) {
        return new DomainException(ErrorCode.VALIDATION_FAILED, message,
                Map.of("errors", List.of(Map.of("field", field, "message", message))));
    }

    static void requireAdmin(Scope scope) {
        if (!scope.has(Role.ADMIN)) {
            throw new DomainException(ErrorCode.FORBIDDEN, "Only an administrator can reopen a month.");
        }
    }

    @Transactional(readOnly = true)
    boolean isClosed(YearMonth m) {
        return periods.findByMonth(m.atDay(1)).map(p -> p.closedAt != null).orElse(false);
    }

    @Transactional(readOnly = true)
    void requireOpen(LocalDate d, String field) {
        YearMonth m = YearMonth.from(d);
        if (isClosed(m)) {
            throw invalid(field, m.format(NAME) + " is closed.");
        }
    }

    @Transactional
    PeriodResponse close(Scope scope, YearMonth m) {
        Books.requireBooks(scope);
        if (!m.isBefore(YearMonth.now(clock.withZone(ZoneId.of("Asia/Manila"))))) {
            throw new DomainException(ErrorCode.INVALID_STATE, m.format(NAME) + " hasn't ended yet.");
        }
        AccountingPeriod p = periods.findByMonth(m.atDay(1)).orElseGet(() -> {
            AccountingPeriod n = new AccountingPeriod();
            n.month = m.atDay(1);
            return n;
        });
        if (p.closedAt != null) {
            throw new DomainException(ErrorCode.INVALID_STATE, m.format(NAME) + " is already closed.");
        }
        int pending = jdbc.queryForObject("select count(*) from expense where status = 'PENDING' "
                + "and spent_on between ? and ?", Integer.class, m.atDay(1), m.atEndOfMonth());
        if (pending > 0) {
            throw new DomainException(ErrorCode.INVALID_STATE, pending + " expenses dated in " + m.format(NAME)
                    + " are waiting for approval.");
        }
        p.closedAt = Instant.now();
        p.closedBy = scope.userId();
        periods.saveAndFlush(p);
        audit.record(AuditAction.PERIOD_CLOSED, "ACCOUNTING_PERIOD", p.id, "Closed " + m.format(NAME), null);
        return toResponse(m, p);
    }

    @Transactional
    PeriodResponse reopen(Scope scope, YearMonth m, String reason) {
        requireAdmin(scope);
        if (reason == null || reason.isBlank()) {
            throw invalid("reason", "Give a reason for reopening.");
        }
        AccountingPeriod p = periods.findByMonth(m.atDay(1)).filter(x -> x.closedAt != null)
                .orElseThrow(() -> new DomainException(ErrorCode.INVALID_STATE, m.format(NAME) + " is not closed."));
        p.closedAt = null;
        p.closedBy = null;
        p.reopenedAt = Instant.now();
        p.reopenedBy = scope.userId();
        p.reopenReason = reason.trim();
        periods.saveAndFlush(p);
        audit.record(AuditAction.PERIOD_REOPENED, "ACCOUNTING_PERIOD", p.id,
                "Reopened " + m.format(NAME) + ": " + p.reopenReason, null);
        return toResponse(m, p);
    }

    @Transactional(readOnly = true)
    List<PeriodResponse> list(Scope scope, int year) {
        Books.requireBooks(scope);
        Map<LocalDate, AccountingPeriod> rows = new HashMap<>();
        periods.findByMonthBetween(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 1))
                .forEach(p -> rows.put(p.month, p));
        return IntStream.rangeClosed(1, 12).mapToObj(i -> YearMonth.of(year, i))
                .map(m -> toResponse(m, rows.get(m.atDay(1)))).toList();
    }

    private PeriodResponse toResponse(YearMonth m, AccountingPeriod p) {
        if (p == null) {
            return new PeriodResponse(m, false, null, null, null, null);
        }
        String by = p.closedBy == null ? null : jdbc.queryForObject(
                "select first_name || ' ' || last_name from app_user where id = ?", String.class, p.closedBy);
        return new PeriodResponse(m, p.closedAt != null, p.closedAt, by, p.reopenedAt, p.reopenReason);
    }
}
