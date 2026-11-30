package ph.thecoffeejunkie.crm.sales;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Published in the verifying transaction; repId is the order's rep (null when unassigned, so no target applies).
 * accountId is where the cash went; cashAmount excludes withholding.
 */
public record PaymentVerified(long orderId, long paymentId, Long repId, Instant verifiedAt, long accountId,
                              BigDecimal cashAmount, LocalDate receivedOn, String orderNumber) {
}
