package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Transfers and owner entries: ADMIN and ACCOUNTANT (SecurityConfig). */
@RestController
@RequestMapping("/api/accounting")
class CashEntryController {

    private final CashEntryService service;

    CashEntryController(CashEntryService service) {
        this.service = service;
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    CashEntryResponse createTransfer(@Valid @RequestBody CashTransferRequest req) {
        return service.transfer(req);
    }

    @PostMapping("/transfers/{id}/void")
    CashEntryResponse voidTransfer(@PathVariable long id, @Valid @RequestBody VoidRequest req) {
        return service.voidTransfer(id, req);
    }

    @PostMapping("/owner-entries")
    @ResponseStatus(HttpStatus.CREATED)
    CashEntryResponse createOwnerEntry(@Valid @RequestBody OwnerEntryRequest req) {
        return service.ownerEntry(req);
    }

    @PostMapping("/owner-entries/{id}/void")
    CashEntryResponse voidOwnerEntry(@PathVariable long id, @Valid @RequestBody VoidRequest req) {
        return service.voidOwnerEntry(id, req);
    }
}
