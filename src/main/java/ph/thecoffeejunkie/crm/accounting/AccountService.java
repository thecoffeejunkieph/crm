package ph.thecoffeejunkie.crm.accounting;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Cash accounts and expense categories. */
@Service
class AccountService {

    private final CashAccountRepository accounts;
    private final ExpenseCategoryRepository categories;
    private final AuditLog audit;
    private final CurrentActor actor;
    private final StatementQueries queries;
    private final Periods periods;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    AccountService(CashAccountRepository accounts, ExpenseCategoryRepository categories, AuditLog audit,
                   CurrentActor actor, StatementQueries queries, Periods periods, NamedParameterJdbcTemplate jdbc,
                   Clock clock) {
        this.queries = queries;
        this.periods = periods;
        this.jdbc = jdbc;
        this.clock = clock;
        this.accounts = accounts;
        this.categories = categories;
        this.audit = audit;
        this.actor = actor;
    }

    private static DomainException invalid(String field, String message) {
        return new DomainException(ErrorCode.VALIDATION_FAILED, message,
                Map.of("errors", List.of(Map.of("field", field, "message", message))));
    }

    @Transactional(readOnly = true)
    List<AccountResponse> list() {
        Books.requireBooks(actor.scope());
        return accounts.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    List<AccountOption> options() {
        return accounts.findByArchivedAtIsNullOrderByNameAsc().stream()
                .map(a -> new AccountOption(a.id, a.name, a.kind)).toList();
    }

    @Transactional
    AccountResponse create(AccountRequest req) {
        Books.requireBooks(actor.scope());
        String name = req.name().trim();
        if (accounts.existsByName(name)) {
            throw invalid("name", "An account with this name already exists.");
        }
        CashAccount a = new CashAccount();
        apply(a, req, name);
        accounts.saveAndFlush(a);
        audit.record(AuditAction.CREATED, "CASH_ACCOUNT", a.id, "Created cash account " + a.name, null);
        return toResponse(a);
    }

    @Transactional
    AccountResponse update(long id, AccountRequest req) {
        Books.requireBooks(actor.scope());
        CashAccount a = find(id);
        String name = req.name().trim();
        if (accounts.existsByNameAndIdNot(name, id)) {
            throw invalid("name", "An account with this name already exists.");
        }
        if (accounts.hasMovements(id)) {
            if (!req.openingDate().equals(a.openingDate)) {
                throw invalid("openingDate", "Cannot change once the account has movements.");
            }
            if (req.openingBalance().compareTo(a.openingBalance) != 0) {
                throw invalid("openingBalance", "Cannot change once the account has movements.");
            }
        }
        if (req.openingDate().isBefore(a.openingDate)) {
            Map<String, Object> skipped = jdbc.queryForMap("select count(*) n, max(occurred_on) last from cash_not_posted "
                    + "where account_id = :a and occurred_on >= :from and occurred_on < :to",
                    Map.of("a", id, "from", req.openingDate(), "to", a.openingDate));
            long n = ((Number) skipped.get("n")).longValue();
            if (n > 0) {
                throw new DomainException(ErrorCode.INVALID_STATE, n + " receipt(s)/payment(s) before " + a.openingDate
                        + " were counted in the opening balance and not posted. Pick an opening date after "
                        + skipped.get("last") + ", or keep " + a.openingDate + ".");
            }
        }
        apply(a, req, name);
        a.updatedAt = Instant.now();
        accounts.saveAndFlush(a);
        audit.record(AuditAction.UPDATED, "CASH_ACCOUNT", id, "Updated cash account " + a.name, null);
        return toResponse(a);
    }

    @Transactional
    void archive(long id) {
        Books.requireBooks(actor.scope());
        CashAccount a = find(id);
        if (a.archivedAt != null) {
            return;
        }
        a.archivedAt = Instant.now();
        a.updatedAt = a.archivedAt;
        accounts.saveAndFlush(a);
        audit.record(AuditAction.ARCHIVED, "CASH_ACCOUNT", id, "Archived cash account " + a.name, null);
    }

    @Transactional(readOnly = true)
    List<CategoryResponse> categories() {
        return categories.findAllByOrderBySectionAscNameAsc().stream().map(AccountService::toResponse).toList();
    }

    @Transactional
    CategoryResponse createCategory(CategoryRequest req) {
        Books.requireBooks(actor.scope());
        String name = req.name().trim();
        if (categories.existsByName(name)) {
            throw invalid("name", "A category with this name already exists.");
        }
        ExpenseCategory c = new ExpenseCategory();
        c.name = name;
        c.section = req.section();
        categories.saveAndFlush(c);
        audit.record(AuditAction.CREATED, "EXPENSE_CATEGORY", c.id, "Created expense category " + c.name, null);
        return toResponse(c);
    }

    @Transactional
    CategoryResponse updateCategory(long id, CategoryRequest req) {
        Books.requireBooks(actor.scope());
        ExpenseCategory c = findCategory(id);
        String name = req.name().trim();
        if (categories.existsByNameAndIdNot(name, id)) {
            throw invalid("name", "A category with this name already exists.");
        }
        if (c.section != req.section() && jdbc.queryForObject("select count(*) from expense where category_id = :c "
                + "and status <> 'PENDING'", Map.of("c", id), Integer.class) > 0) {
            throw invalid("section", "This category already has posted expenses, so its section can't change.");
        }
        c.name = name;
        c.section = req.section();
        c.updatedAt = Instant.now();
        categories.saveAndFlush(c);
        audit.record(AuditAction.UPDATED, "EXPENSE_CATEGORY", id, "Updated expense category " + c.name, null);
        return toResponse(c);
    }

    @Transactional
    void archiveCategory(long id) {
        Books.requireBooks(actor.scope());
        ExpenseCategory c = findCategory(id);
        if (c.archivedAt != null) {
            return;
        }
        c.archivedAt = Instant.now();
        c.updatedAt = c.archivedAt;
        categories.saveAndFlush(c);
        audit.record(AuditAction.ARCHIVED, "EXPENSE_CATEGORY", id, "Archived expense category " + c.name, null);
    }

    private CashAccount find(long id) {
        return accounts.findById(id).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Account not found"));
    }

    private ExpenseCategory findCategory(long id) {
        return categories.findById(id).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Category not found"));
    }

    private static void apply(CashAccount a, AccountRequest req, String name) {
        a.name = name;
        a.kind = req.kind();
        a.openingBalance = req.openingBalance().setScale(2, RoundingMode.HALF_UP);
        a.openingDate = req.openingDate();
    }

    private AccountResponse toResponse(CashAccount a) {
        BigDecimal balance = a.openingBalance.add(queries.net(a.id, a.openingDate, today()));
        return new AccountResponse(a.id, a.name, a.kind, a.openingBalance, a.openingDate, balance,
                a.archivedAt != null, a.version);
    }

    private static CategoryResponse toResponse(ExpenseCategory c) {
        return new CategoryResponse(c.id, c.name, c.section, c.archivedAt != null, c.version);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.of("Asia/Manila")));
    }

    /** {@code id} is null for Unassigned. */
    @Transactional(readOnly = true)
    AccountStatement statement(Long id, LocalDate from, LocalDate to) {
        Books.requireBooks(actor.scope());
        if (to.isBefore(from)) {
            throw invalid("to", "The end date must not be before the start date.");
        }
        CashAccount a = id == null ? null : find(id);
        BigDecimal opening = queries.net(id, null, from.minusDays(1));
        BigDecimal start = opening;
        List<StatementLine> lines = new ArrayList<>();
        if (a != null && a.openingDate.isBefore(from)) {
            start = start.add(a.openingBalance);
            opening = start;
        } else if (a != null && !a.openingDate.isAfter(to)) {
            // opening date inside the range: the opening balance is the first line
            BigDecimal ob = a.openingBalance;
            start = start.add(ob);
            lines.add(new StatementLine(0, a.openingDate, "Opening balance", null, 0,
                    ob.signum() >= 0 ? ob : BigDecimal.ZERO, ob.signum() < 0 ? ob.negate() : BigDecimal.ZERO, start));
        }
        lines.addAll(queries.lines(id, from, to, start));
        BigDecimal closing = lines.isEmpty() ? opening : lines.get(lines.size() - 1).balance();
        boolean closed = true;
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            closed &= periods.isClosed(m);
        }
        return new AccountStatement(id, a == null ? "Unassigned" : a.name, from, to, closed, opening, lines, closing);
    }

    @Transactional
    String statementCsv(Long id, LocalDate from, LocalDate to) {
        AccountStatement s = statement(id, from, to);
        List<List<?>> rows = new ArrayList<>();
        s.lines().forEach(l -> rows.add(java.util.Arrays.asList(l.date(), l.description(), l.sourceType(),
                l.movementId() == 0 ? null : l.sourceId(), l.in(), l.out(), l.balance())));
        rows.add(0, java.util.Arrays.asList(from, "Balance brought forward", null, null, null, null, s.opening()));
        audit.record(AuditAction.EXPORTED, "CASH_ACCOUNT", id, "Exported statement of " + s.accountName(), null);
        return Csv.write(List.of("Date", "Description", "Source", "Source id", "In", "Out", "Balance"), rows);
    }

    @Transactional
    Map<String, Integer> assign(AssignRequest req) {
        Books.requireBooks(actor.scope());
        CashAccount a = accounts.findById(req.accountId())
                .orElseThrow(() -> invalid("accountId", "Account not found."));
        if (a.archivedAt != null) {
            throw invalid("accountId", "This account is archived.");
        }
        List<Long> ids = req.movementIds().stream().distinct().toList();
        List<LocalDate> dates = jdbc.query("select occurred_on from cash_movement where id in (:ids) "
                + "and account_id is null", new MapSqlParameterSource("ids", ids),
                (rs, i) -> rs.getObject("occurred_on", LocalDate.class));
        if (dates.size() != ids.size()) {
            throw invalid("movementIds", "Only Unassigned movements can be assigned.");
        }
        for (LocalDate d : dates) {
            periods.requireOpen(d, "movementIds");
            if (d.isBefore(a.openingDate)) {
                throw invalid("movementIds", "A movement is dated before the account's opening date.");
            }
        }
        jdbc.update("update cash_movement set account_id = :acc where id in (:ids) and account_id is null",
                new MapSqlParameterSource("ids", ids).addValue("acc", a.id));
        audit.record(AuditAction.UPDATED, "CASH_ACCOUNT", a.id,
                "Assigned " + ids.size() + " unassigned movements to " + a.name, null);
        return Map.of("assigned", ids.size());
    }
}
