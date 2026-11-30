package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Checked in the service after the ADMIN check, so a non-admin gets 403 rather than 400. */
record RejectExpenseRequest(@NotNull Long version, @NotBlank @Size(max = 500) String reason) {
}
