package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One cash movement to record; {@code dateField} names the request field to blame when {@code on} is refused. */
public record Posting(Long accountId, LocalDate on, String dateField, Direction direction, BigDecimal amount,
                      Activity activity, CashLine line, SourceType sourceType, long sourceId, String description) {
}
