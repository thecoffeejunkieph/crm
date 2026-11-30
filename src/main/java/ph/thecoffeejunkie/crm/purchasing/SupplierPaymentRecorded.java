package ph.thecoffeejunkie.crm.purchasing;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Published in the recording transaction; the cash leaves accountId. */
public record SupplierPaymentRecorded(long paymentId, long supplierId, String supplierCode, long accountId,
                                      BigDecimal amount, LocalDate paidOn) {
}
