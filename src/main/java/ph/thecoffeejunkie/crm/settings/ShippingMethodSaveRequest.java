package ph.thecoffeejunkie.crm.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShippingMethodSaveRequest(@NotBlank @Size(max = 40) String name, Long version) {

    public ShippingMethodSaveRequest {
        name = name == null ? null : name.trim();
    }
}
