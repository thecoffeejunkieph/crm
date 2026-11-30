package ph.thecoffeejunkie.crm.accounting;

import ph.thecoffeejunkie.crm.sales.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

record ExpenseResponse(long id, String number, LocalDate spentOn, long categoryId, String categoryName,
                              CategorySection section, String description, long accountId, String accountName,
                              PaymentMethod method, Long supplierId, String supplierName, String payeeName, String payeeTin,
                              String orNumber, VatTreatment vatTreatment, BigDecimal grossAmount,
                              BigDecimal netAmount, BigDecimal inputVat, BigDecimal ewtPct, BigDecimal ewtAmount,
                              BigDecimal cashPaid, ExpenseStatus status, String receiptUrl, String form2307Url,
                              String rejectReason, String voidReason, LocalDate voidedOn, long recordedBy,
                              String recordedByName, long version) {
}
