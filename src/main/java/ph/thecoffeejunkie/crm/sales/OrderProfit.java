package ph.thecoffeejunkie.crm.sales;

import java.math.BigDecimal;

/** Ex-VAT, shipping-free profit of one order. Admin only. marginPct is null when no costed line has sales. */
public record OrderProfit(BigDecimal sales, BigDecimal cost, BigDecimal profit, BigDecimal marginPct,
                          int linesWithoutCost, boolean estimate) {
}
