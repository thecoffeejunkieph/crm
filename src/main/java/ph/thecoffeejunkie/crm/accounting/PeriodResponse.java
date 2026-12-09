package ph.thecoffeejunkie.crm.accounting;

import java.time.Instant;
import java.time.YearMonth;

record PeriodResponse(YearMonth month, boolean closed, Instant closedAt, String closedBy, Instant reopenedAt,
                      String reopenReason) {
}
