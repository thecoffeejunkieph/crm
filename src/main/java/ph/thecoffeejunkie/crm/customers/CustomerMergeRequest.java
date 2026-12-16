package ph.thecoffeejunkie.crm.customers;

import jakarta.validation.constraints.NotNull;

/** repId null = leave the kept customer without a rep. */
public record CustomerMergeRequest(@NotNull Long duplicateId, Long repId, @NotNull Long version,
                                   @NotNull Long duplicateVersion) {
}
