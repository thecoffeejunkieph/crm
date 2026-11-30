package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.NotNull;

/** Checked in the service after the ADMIN check, so a non-admin gets 403 rather than 400. */
record ApproveExpenseRequest(@NotNull Long version) {
}
