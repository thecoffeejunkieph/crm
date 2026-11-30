package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.files.StorageService;
import ph.thecoffeejunkie.crm.identity.Users;
import ph.thecoffeejunkie.crm.notifications.NotificationType;
import ph.thecoffeejunkie.crm.notifications.Notifications;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.DocumentCounters;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;
import ph.thecoffeejunkie.crm.shared.PageQuery;
import ph.thecoffeejunkie.crm.shared.PageResponse;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.Scope;
import ph.thecoffeejunkie.crm.shared.SortRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Recording expenses. SALES/WAREHOUSE see and touch only their own; books roles post at once. */
@Service
class ExpenseService {

    static final String ENTITY = "EXPENSE";
    private static final Set<String> SORTABLE = Set.of("spentOn", "number", "grossAmount", "status");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "spentOn");

    private final ExpenseRepository repo;
    private final ExpenseCategoryRepository categories;
    private final CashAccountRepository accounts;
    private final CashPosting posting;
    private final Periods periods;
    private final DocumentCounters counters;
    private final Notifications notifications;
    private final StorageService storage;
    private final AuditLog audit;
    private final CurrentActor actor;
    private final Users users;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    ExpenseService(ExpenseRepository repo, ExpenseCategoryRepository categories, CashAccountRepository accounts,
                   CashPosting posting, Periods periods, DocumentCounters counters, Notifications notifications,
                   StorageService storage, AuditLog audit, CurrentActor actor, Users users, JdbcTemplate jdbc, Clock clock) {
        this.repo = repo;
        this.categories = categories;
        this.accounts = accounts;
        this.posting = posting;
        this.periods = periods;
        this.counters = counters;
        this.notifications = notifications;
        this.storage = storage;
        this.audit = audit;
        this.actor = actor;
        this.users = users;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    PageResponse<ExpenseResponse> list(ExpenseFilter f, PageQuery page) {
        Scope s = actor.scope();
        Specification<Expense> spec = Specification.allOf(
                (r, q, cb) -> Books.isBooks(s) ? null : cb.equal(r.get("recordedBy"), s.userId()),
                (r, q, cb) -> f.month() == null ? null
                        : cb.between(r.get("spentOn"), f.month().atDay(1), f.month().atEndOfMonth()),
                (r, q, cb) -> f.categoryId() == null ? null : cb.equal(r.get("categoryId"), f.categoryId()),
                (r, q, cb) -> f.status() == null ? null : cb.equal(r.get("status"), f.status()),
                (r, q, cb) -> f.accountId() == null ? null : cb.equal(r.get("accountId"), f.accountId()));
        var sort = SortRequest.<Expense>of(page, SORTABLE, Map.of(), Map.of(), DEFAULT_SORT);
        Page<Expense> found = repo.findAll(spec.and(sort.orderSpec()), sort.pageable());
        return new PageResponse<>(found.getNumber() + 1, found.getSize(), found.getTotalPages(),
                found.getTotalElements(), toResponses(found.getContent()));
    }

    @Transactional(readOnly = true)
    ExpenseResponse get(long id) {
        return toResponses(List.of(visible(id))).getFirst();
    }

    @Transactional
    ExpenseResponse create(Scope s, ExpenseRequest req) {
        ExpenseCategory cat = validate(req);
        Expense e = new Expense();
        e.number = counters.format("EXP", "EXPENSE");
        e.recordedBy = s.userId();
        apply(e, req);
        if (Books.isBooks(s)) {
            e.status = ExpenseStatus.APPROVED;
            e.approvedBy = s.userId();
            e.approvedAt = Instant.now();
            repo.saveAndFlush(e);
            post(e, cat);
        } else {
            periods.requireOpen(e.spentOn, "spentOn");
            e.status = ExpenseStatus.PENDING;
            repo.saveAndFlush(e);
            notifications.toRole(Role.ADMIN, NotificationType.EXPENSE_SUBMITTED, ENTITY, e.id,
                    "Expense to approve", e.number + " ₱" + e.grossAmount.toPlainString());
        }
        audit.record(AuditAction.EXPENSE_RECORDED, ENTITY, e.id, "Recorded expense " + e.number, null);
        return toResponses(List.of(e)).getFirst();
    }

    @Transactional
    ExpenseResponse update(Scope s, long id, ExpenseRequest req) {
        Expense e = pendingOwn(s, id);
        if (req.version() != null && req.version() != e.version) {
            throw new DomainException(ErrorCode.STALE_VERSION, "Expense changed; reload it.");
        }
        validate(req);
        periods.requireOpen(req.spentOn(), "spentOn");
        apply(e, req);
        e.updatedAt = Instant.now();
        repo.saveAndFlush(e);
        audit.record(AuditAction.EXPENSE_UPDATED, ENTITY, id, "Updated expense " + e.number, null);
        return toResponses(List.of(e)).getFirst();
    }

    @Transactional
    void delete(Scope s, long id) {
        Expense e = pendingOwn(s, id);
        repo.delete(e);
        repo.flush();
        audit.record(AuditAction.EXPENSE_DELETED, ENTITY, id, "Deleted expense " + e.number, null);
    }

    /** ADMIN only. Posts like a books-role expense; a closed month refuses it and the expense stays PENDING. */
    @Transactional
    ExpenseResponse approve(Scope s, long id, ApproveExpenseRequest req) {
        requireAdmin(s, "approve");
        Expense e = pendingForDecision(id, req.version());
        e.status = ExpenseStatus.APPROVED;
        e.approvedBy = s.userId();
        e.approvedAt = Instant.now();
        e.updatedAt = Instant.now();
        repo.saveAndFlush(e);
        post(e, categories.findById(e.categoryId).orElseThrow());
        audit.record(AuditAction.EXPENSE_APPROVED, ENTITY, id, "Approved expense " + e.number, null);
        return toResponses(List.of(e)).getFirst();
    }

    /** ADMIN only. Nothing is posted; the recorder is told why. */
    @Transactional
    ExpenseResponse reject(Scope s, long id, RejectExpenseRequest req) {
        requireAdmin(s, "reject");
        String reason = cleanReason(req.reason());
        Expense e = pendingForDecision(id, req.version());
        e.status = ExpenseStatus.REJECTED;
        e.rejectReason = reason;
        e.updatedAt = Instant.now();
        repo.saveAndFlush(e);
        notifications.toUser(e.recordedBy, NotificationType.EXPENSE_REJECTED, ENTITY, id,
                "Expense rejected", e.number + ": " + reason);
        audit.record(AuditAction.EXPENSE_REJECTED, ENTITY, id, "Rejected expense " + e.number + ": " + reason, null);
        return toResponses(List.of(e)).getFirst();
    }

    /** Books roles. Reverses the posting, dated today; the expense keeps its own date. */
    @Transactional
    ExpenseResponse voidExpense(Scope s, long id, VoidRequest req) {
        Books.requireBooks(s);
        String reason = cleanReason(req.reason());
        Expense e = visible(id);
        if (e.status != ExpenseStatus.APPROVED) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Only an approved expense can be voided.");
        }
        posting.reverse(SourceType.EXPENSE, id);
        e.status = ExpenseStatus.VOID;
        e.voidReason = reason;
        e.voidedOn = LocalDate.now(clock.withZone(ZoneId.of("Asia/Manila")));
        e.updatedAt = Instant.now();
        repo.saveAndFlush(e);
        audit.record(AuditAction.EXPENSE_VOIDED, ENTITY, id, "Voided expense " + e.number + ": " + reason, null);
        return toResponses(List.of(e)).getFirst();
    }

    private static void requireAdmin(Scope s, String verb) {
        if (!s.has(Role.ADMIN)) {
            throw new DomainException(ErrorCode.FORBIDDEN, "Only an administrator can " + verb + " an expense.");
        }
    }

    private static String cleanReason(String raw) {
        String reason = raw == null ? "" : raw.trim();
        if (reason.isEmpty() || reason.length() > 500) {
            throw Periods.invalid("reason", "Give a reason of up to 500 characters.");
        }
        return reason;
    }

    private Expense pendingForDecision(long id, Long version) {
        Expense e = visible(id);
        if (version == null) {
            throw Periods.invalid("version", "Version is required.");
        }
        if (version != e.version) {
            throw new DomainException(ErrorCode.STALE_VERSION, "Expense changed; reload it.");
        }
        if (e.status != ExpenseStatus.PENDING) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Only a pending expense can be decided.");
        }
        return e;
    }

    @Transactional
    ExpenseResponse attachReceipt(long id, MultipartFile file) {
        return attach(id, file, "expenses/receipt", (e, k) -> e.receiptKey = k, e -> e.receiptKey);
    }

    @Transactional
    ExpenseResponse attach2307(long id, MultipartFile file) {
        return attach(id, file, "expenses/2307", (e, k) -> e.form2307Key = k, e -> e.form2307Key);
    }

    /** One file per slot; a new upload replaces the old one. Any status but VOID. */
    private ExpenseResponse attach(long id, MultipartFile file, String prefix, BiConsumer<Expense, String> set,
                                   Function<Expense, String> get) {
        Expense e = visible(id);
        if (e.status == ExpenseStatus.VOID) {
            throw new DomainException(ErrorCode.INVALID_STATE, "A voided expense takes no new files.");
        }
        if (file == null || file.isEmpty()) {
            throw Periods.invalid("file", "Choose a file.");
        }
        String old = get.apply(e);
        set.accept(e, storage.store(prefix, file, StorageService.PROOF_TYPES));
        e.updatedAt = Instant.now();
        repo.saveAndFlush(e);
        storage.deleteQuietly(old);
        audit.record(AuditAction.ATTACHMENT_ADDED, ENTITY, id, "Attached a file to expense " + e.number, null);
        return toResponses(List.of(e)).getFirst();
    }

    /** Posts the cash paid out of the account; the category's section picks activity and line. */
    private void post(Expense e, ExpenseCategory cat) {
        Activity activity = cat.section == CategorySection.ASSET_PURCHASE ? Activity.INVESTING : Activity.OPERATING;
        CashLine line = switch (cat.section) {
            case ASSET_PURCHASE -> CashLine.ASSET_PURCHASES;
            case TAX_REMITTANCE -> CashLine.TAXES;
            default -> CashLine.EXPENSES;
        };
        posting.post(new Posting(e.accountId, e.spentOn, "spentOn", Direction.OUT, e.cashPaid, activity, line,
                SourceType.EXPENSE, e.id, e.number + " " + cat.name));
    }

    private ExpenseCategory validate(ExpenseRequest req) {
        ExpenseCategory cat = categories.findById(req.categoryId()).filter(c -> c.archivedAt == null)
                .orElseThrow(() -> Periods.invalid("categoryId", "Pick an active category."));
        accounts.findById(req.accountId()).filter(a -> a.archivedAt == null)
                .orElseThrow(() -> Periods.invalid("accountId", "Pick an active account."));
        if (req.supplierId() != null && jdbc.queryForObject("select count(*) from supplier where id = ?",
                Integer.class, req.supplierId()) == 0) {
            throw Periods.invalid("supplierId", "Supplier not found.");
        }
        return cat;
    }

    private static void apply(Expense e, ExpenseRequest req) {
        e.spentOn = req.spentOn();
        e.categoryId = req.categoryId();
        e.description = req.description() == null ? "" : req.description().trim();
        e.accountId = req.accountId();
        e.method = req.method();
        e.supplierId = req.supplierId();
        e.payeeName = blankToNull(req.payeeName());
        e.payeeTin = blankToNull(req.payeeTin());
        e.orNumber = blankToNull(req.orNumber());
        e.vatTreatment = req.vatTreatment();
        e.ewtPct = req.ewtPct() == null ? BigDecimal.ZERO : req.ewtPct();
        ExpenseMath.Amounts a = ExpenseMath.compute(req.grossAmount(), req.vatTreatment(), e.ewtPct);
        e.grossAmount = req.grossAmount().setScale(2, RoundingMode.HALF_UP);
        e.netAmount = a.net();
        e.inputVat = a.inputVat();
        e.ewtAmount = a.ewt();
        e.cashPaid = a.cashPaid();
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    /** Own expenses for SALES/WAREHOUSE (others' look missing), anything for books roles. */
    private Expense visible(long id) {
        Scope s = actor.scope();
        return repo.findById(id).filter(e -> Books.isBooks(s) || e.recordedBy == s.userId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Expense not found"));
    }

    /** Edit/delete gate: PENDING only, by the recorder or an ADMIN. */
    private Expense pendingOwn(Scope s, long id) {
        Expense e = visible(id);
        if (!s.has(Role.ADMIN) && e.recordedBy != s.userId()) {
            throw new DomainException(ErrorCode.FORBIDDEN, "Only the recorder or an administrator can change this.");
        }
        if (e.status != ExpenseStatus.PENDING) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Only a pending expense can be changed.");
        }
        return e;
    }

    private List<ExpenseResponse> toResponses(List<Expense> rows) {
        Map<Long, ExpenseCategory> cats = new HashMap<>();
        categories.findAllById(rows.stream().map(e -> e.categoryId).distinct().toList())
                .forEach(c -> cats.put(c.id, c));
        Map<Long, String> accountNames = new HashMap<>();
        accounts.findAllById(rows.stream().map(e -> e.accountId).distinct().toList())
                .forEach(a -> accountNames.put(a.id, a.name));
        Map<Long, String> people = users.displayNames(rows.stream().map(e -> e.recordedBy).distinct().toList());
        Map<Long, String> suppliers = new HashMap<>();
        List<Long> supplierIds = rows.stream().map(e -> e.supplierId).filter(java.util.Objects::nonNull).distinct().toList();
        if (!supplierIds.isEmpty()) {
            jdbc.query("select id, name from supplier where id in (" + String.join(",", supplierIds.stream()
                    .map(String::valueOf).toList()) + ")", rs -> {
                suppliers.put(rs.getLong(1), rs.getString(2));
            });
        }
        return rows.stream().map(e -> new ExpenseResponse(e.id, e.number, e.spentOn, e.categoryId,
                cats.get(e.categoryId).name, cats.get(e.categoryId).section, e.description, e.accountId,
                accountNames.get(e.accountId), e.method, e.supplierId, suppliers.get(e.supplierId), e.payeeName, e.payeeTin, e.orNumber,
                e.vatTreatment, e.grossAmount, e.netAmount, e.inputVat, e.ewtPct, e.ewtAmount, e.cashPaid, e.status,
                presign(e.receiptKey), presign(e.form2307Key), e.rejectReason, e.voidReason, e.voidedOn,
                e.recordedBy, people.get(e.recordedBy), e.version)).toList();
    }

    private String presign(String key) {
        return key == null ? null : storage.presignedUrl(key);
    }
}
