package ph.thecoffeejunkie.crm.insights;

/** Published when an ad spend row is removed. */
public record AdSpendCleared(long adSpendId, java.time.YearMonth month) {
}
