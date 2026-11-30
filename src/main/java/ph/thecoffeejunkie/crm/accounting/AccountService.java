package ph.thecoffeejunkie.crm.accounting;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.math.RoundingMode;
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

    AccountService(CashAccountRepository accounts, ExpenseCategoryRepository categories, AuditLog audit,
                   CurrentActor actor) {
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

    // ponytail: balance = opening until Task 9 adds the ledger sum
    private AccountResponse toResponse(CashAccount a) {
        return new AccountResponse(a.id, a.name, a.kind, a.openingBalance, a.openingDate, a.openingBalance,
                a.archivedAt != null, a.version);
    }

    private static CategoryResponse toResponse(ExpenseCategory c) {
        return new CategoryResponse(c.id, c.name, c.section, c.archivedAt != null, c.version);
    }
}
