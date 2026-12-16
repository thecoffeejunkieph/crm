package ph.thecoffeejunkie.crm.customers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CustomerResponse(long id, CustomerType type, String displayName, String businessName, String tin,
                               String address, String phone, String email, BigDecimal creditLimit,
                               long paymentTermId, String paymentTermName, int paymentTermDays, TaxTreatment taxTreatment, Long assignedRepId, String assignedRepName, Long sourceId, String sourceName,
                               String notes, String socialMedia, Long convertedFromLeadId, List<ContactResponse> contacts,
                               Long shippingMethodId, String shippingMethodName, Instant archivedAt, long version,
                               Long mergedIntoId, String mergedIntoName) {
}
