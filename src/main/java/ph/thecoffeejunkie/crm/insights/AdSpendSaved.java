package ph.thecoffeejunkie.crm.insights;

import java.math.BigDecimal;
import java.time.YearMonth;

/** Published on every ad spend upsert; accountId is null when the amount is zero. */
public record AdSpendSaved(long adSpendId, YearMonth month, String sourceName, BigDecimal amount, Long accountId) {
}
