package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.PageQuery;
import ph.thecoffeejunkie.crm.shared.PageResponse;

import java.time.YearMonth;

/** Open to all staff roles (SecurityConfig); the service enforces own-only and status rules. */
@RestController
@RequestMapping("/api/accounting/expenses")
class ExpenseController {

    private final ExpenseService service;
    private final CurrentActor actor;

    ExpenseController(ExpenseService service, CurrentActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping
    PageResponse<ExpenseResponse> listExpenses(@RequestParam(required = false) YearMonth month,
                                       @RequestParam(required = false) Long categoryId,
                                       @RequestParam(required = false) ExpenseStatus status,
                                       @RequestParam(required = false) Long accountId, PageQuery page) {
        return service.list(new ExpenseFilter(month, categoryId, status, accountId), page);
    }

    @GetMapping("/{id}")
    ExpenseResponse getExpense(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ExpenseResponse createExpense(@Valid @RequestBody ExpenseRequest req) {
        return service.create(actor.scope(), req);
    }

    @PutMapping("/{id}")
    ExpenseResponse updateExpense(@PathVariable long id, @Valid @RequestBody ExpenseRequest req) {
        return service.update(actor.scope(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteExpense(@PathVariable long id) {
        service.delete(actor.scope(), id);
    }

    @PutMapping(value = "/{id}/receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ExpenseResponse attachExpenseReceipt(@PathVariable long id, @RequestPart("file") MultipartFile file) {
        return service.attachReceipt(id, file);
    }

    @PutMapping(value = "/{id}/form-2307", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ExpenseResponse attachExpenseForm2307(@PathVariable long id, @RequestPart("file") MultipartFile file) {
        return service.attach2307(id, file);
    }

    // No @Valid: the service checks the role first so a non-admin gets 403 rather than 400.
    @PostMapping("/{id}/approve")
    ExpenseResponse approveExpense(@PathVariable long id, @RequestBody ApproveExpenseRequest req) {
        return service.approve(actor.scope(), id, req);
    }

    @PostMapping("/{id}/reject")
    ExpenseResponse rejectExpense(@PathVariable long id, @RequestBody RejectExpenseRequest req) {
        return service.reject(actor.scope(), id, req);
    }

    @PostMapping("/{id}/void")
    ExpenseResponse voidExpense(@PathVariable long id, @RequestBody VoidRequest req) {
        return service.voidExpense(actor.scope(), id, req);
    }
}
