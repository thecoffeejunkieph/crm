package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Unassigned has a null {@code accountId} and the name "Unassigned". */
record AccountStatement(Long accountId, String accountName, LocalDate from, LocalDate to, boolean closed,
                        BigDecimal opening, List<StatementLine> lines, BigDecimal closing) {
}
