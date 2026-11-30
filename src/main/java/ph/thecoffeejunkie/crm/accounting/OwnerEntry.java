package ph.thecoffeejunkie.crm.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "owner_entry")
class OwnerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Enumerated(EnumType.STRING)
    OwnerEntryKind kind;
    Long accountId;
    BigDecimal amount;
    LocalDate entryDate;
    String notes;
    LocalDate voidedOn;
    Long createdBy;
    Instant createdAt = Instant.now();
}
