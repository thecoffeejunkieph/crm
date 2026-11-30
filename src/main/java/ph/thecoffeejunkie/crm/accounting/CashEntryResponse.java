package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A transfer (from/to set) or an owner entry (kind/account set); the other side's fields are null. */
record CashEntryResponse(long id, Long fromAccountId, Long toAccountId, OwnerEntryKind kind, Long accountId,
                         BigDecimal amount, LocalDate date, String reference, String notes, LocalDate voidedOn) {
}
