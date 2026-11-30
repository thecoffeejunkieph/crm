package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;

/** One cash flow line: IN positive, OUT negative. */
record CashFlowRow(CashLine line, String label, BigDecimal amount) {
}
