package ph.thecoffeejunkie.crm.settings;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record PaymentTermRequest(@NotBlank @Size(max = 40) String name,
                                 @NotNull @PositiveOrZero @Max(365) Integer days, Long version) {

    public PaymentTermRequest {
        name = name == null ? null : name.trim();
    }
}
