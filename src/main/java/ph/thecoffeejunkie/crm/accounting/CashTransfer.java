package ph.thecoffeejunkie.crm.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "cash_transfer")
class CashTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    Long fromAccountId;
    Long toAccountId;
    BigDecimal amount;
    LocalDate transferredOn;
    String reference;
    String notes;
    LocalDate voidedOn;
    Long createdBy;
    Instant createdAt = Instant.now();
}
