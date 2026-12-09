package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

record OwnerEntryRequest(@NotNull OwnerEntryKind kind, @NotNull Long accountId,
                         @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
                         @NotNull LocalDate entryDate, @Size(max = 1000) String notes) {
}
