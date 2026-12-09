package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

record AssignRequest(@NotEmpty List<Long> movementIds, @NotNull Long accountId) {
}
