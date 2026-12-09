package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

record CashTransferRequest(@NotNull Long fromAccountId, @NotNull Long toAccountId,
                       @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
                       @NotNull LocalDate transferredOn, @Size(max = 100) String reference,
                       @Size(max = 1000) String notes) {
}
