package ph.thecoffeejunkie.crm.sales;

import jakarta.validation.constraints.NotNull;

/** accountId is the cash account the verified money is posted into. */
public record VerifyPaymentRequest(@NotNull Long version, @NotNull Long accountId) {
}
