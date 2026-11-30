package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;

/** One account's cash flow; Unassigned has a null {@code accountId}. {@code in}/{@code out} exclude transfers. */
record AccountFlow(Long accountId, String name, boolean archived, BigDecimal opening, BigDecimal in, BigDecimal out,
                   BigDecimal transfersIn, BigDecimal transfersOut, BigDecimal closing) {
}
