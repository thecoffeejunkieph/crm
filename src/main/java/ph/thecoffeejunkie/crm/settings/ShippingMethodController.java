package ph.thecoffeejunkie.crm.settings;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.Role;

import java.util.List;

@RestController
@RequestMapping("/api/shipping-methods")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES', 'WAREHOUSE', 'ACCOUNTANT')")
class ShippingMethodController {

    private final ShippingMethods items;
    private final CurrentActor actor;

    ShippingMethodController(ShippingMethods items, CurrentActor actor) {
        this.items = items;
        this.actor = actor;
    }

    @GetMapping
    List<ShippingMethodResponse> list(@RequestParam(defaultValue = "false") boolean includeArchived) {
        return items.list(includeArchived && actor.scope().role() == Role.ADMIN);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ShippingMethodResponse add(@Valid @RequestBody ShippingMethodSaveRequest req) {
        return items.add(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ShippingMethodResponse save(@PathVariable long id, @Valid @RequestBody ShippingMethodSaveRequest req) {
        return items.rename(id, req);
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasRole('ADMIN')")
    ShippingMethodResponse archive(@PathVariable long id) {
        return items.setArchived(id, true);
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    ShippingMethodResponse restore(@PathVariable long id) {
        return items.setArchived(id, false);
    }
}
