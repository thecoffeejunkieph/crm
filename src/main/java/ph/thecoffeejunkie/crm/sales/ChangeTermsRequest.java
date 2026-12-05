package ph.thecoffeejunkie.crm.sales;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ChangeTermsRequest(@NotNull Long paymentTermId, @NotNull Long version, @NotBlank @Size(max = 500) String reason) {
}
