package ph.thecoffeejunkie.crm.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ph.thecoffeejunkie.crm.sales.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "expense")
class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String number;
    LocalDate spentOn;
    Long categoryId;
    String description;
    Long accountId;
    @Enumerated(EnumType.STRING)
    PaymentMethod method;
    Long supplierId;
    String payeeName;
    String payeeTin;
    String orNumber;
    @Enumerated(EnumType.STRING)
    VatTreatment vatTreatment;
    BigDecimal grossAmount;
    BigDecimal netAmount;
    BigDecimal inputVat;
    BigDecimal ewtPct;
    BigDecimal ewtAmount;
    BigDecimal cashPaid;
    String form2307Key;
    @Enumerated(EnumType.STRING)
    ExpenseStatus status;
    String receiptKey;
    String rejectReason;
    String voidReason;
    LocalDate voidedOn;
    Long recordedBy;
    Long approvedBy;
    Instant approvedAt;
    Instant createdAt = Instant.now();
    Instant updatedAt = Instant.now();
    @Version
    long version;
}
