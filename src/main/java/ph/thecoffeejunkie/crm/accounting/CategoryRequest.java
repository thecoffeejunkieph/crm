package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record CategoryRequest(@NotBlank @Size(max = 80) String name, @NotNull CategorySection section) {
}
