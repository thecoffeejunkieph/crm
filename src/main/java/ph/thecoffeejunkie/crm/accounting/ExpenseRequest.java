package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ph.thecoffeejunkie.crm.sales.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

record ExpenseRequest(
        @NotNull LocalDate spentOn,
        @NotNull Long categoryId,
        @Size(max = 500) String description,
        @NotNull Long accountId,
        @NotNull PaymentMethod method,
        Long supplierId,
        @Size(max = 200) String payeeName,
        @Size(max = 32) String payeeTin,
        @Size(max = 50) String orNumber,
        @NotNull VatTreatment vatTreatment,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal grossAmount,
        @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ewtPct,
        Long version) {
}
