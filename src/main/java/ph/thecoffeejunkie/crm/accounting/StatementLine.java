package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One statement row; the synthetic opening-balance row has movementId 0 and no sourceType. */
record StatementLine(long movementId, LocalDate date, String description, SourceType sourceType, long sourceId,
                     BigDecimal in, BigDecimal out, BigDecimal balance) {
}
