package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;

/** One P&L row. {@code gross_margin_pct} carries percents (1 dp) and is null where net revenue is 0. */
record PnlLine(String key, String label, String group, BigDecimal thisMonth, BigDecimal lastMonth, BigDecimal change,
               BigDecimal ytd) {
}
