package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code balance} is opening plus movements to date. */
record AccountResponse(long id, String name, AccountKind kind, BigDecimal openingBalance, LocalDate openingDate,
                       BigDecimal balance, boolean archived, long version) {
}
