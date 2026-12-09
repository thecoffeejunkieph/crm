package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Accounts: ADMIN and ACCOUNTANT (SecurityConfig). The options list is open to all staff. */
@RestController
@RequestMapping("/api/accounting")
class AccountController {

    private final AccountService service;

    AccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping("/accounts")
    List<AccountResponse> listAccounts() {
        return service.list();
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    AccountResponse createAccount(@Valid @RequestBody AccountRequest req) {
        return service.create(req);
    }

    @PutMapping("/accounts/{id}")
    AccountResponse updateAccount(@PathVariable long id, @Valid @RequestBody AccountRequest req) {
        return service.update(id, req);
    }

    @PostMapping("/accounts/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archiveAccount(@PathVariable long id) {
        service.archive(id);
    }

    @GetMapping("/account-options")
    List<AccountOption> accountOptions() {
        return service.options();
    }

    @GetMapping("/accounts/{id}/statement")
    AccountStatement accountStatement(@PathVariable String id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.statement("unassigned".equals(id) ? null : Long.valueOf(id), from, to);
    }

    @GetMapping("/accounts/{id}/statement.csv")
    ResponseEntity<byte[]> accountStatementCsv(@PathVariable String id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return AccountingReportController.csv(service.statementCsv("unassigned".equals(id) ? null : Long.valueOf(id),
                from, to), "statement-" + id + "-" + from + "-" + to + ".csv");
    }

    @PostMapping("/movements/assign")
    Map<String, Integer> assignMovements(@Valid @RequestBody AssignRequest req) {
        return service.assign(req);
    }
}
