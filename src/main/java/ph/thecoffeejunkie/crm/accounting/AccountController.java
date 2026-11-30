package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
}
