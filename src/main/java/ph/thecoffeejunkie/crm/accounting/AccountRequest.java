package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

record AccountRequest(@NotBlank @Size(max = 80) String name, @NotNull AccountKind kind,
                      @NotNull @Digits(integer = 12, fraction = 2) BigDecimal openingBalance,
                      @NotNull LocalDate openingDate) {
}
