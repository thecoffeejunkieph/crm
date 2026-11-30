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
@Table(name = "cash_movement")
class CashMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    Long accountId;
    LocalDate occurredOn;
    @Enumerated(EnumType.STRING)
    Direction direction;
    BigDecimal amount;
    @Enumerated(EnumType.STRING)
    Activity activity;
    String line;
    @Enumerated(EnumType.STRING)
    SourceType sourceType;
    long sourceId;
    String description;
    Long reversesId;
    Long reversedBy;
    Long createdBy;
    Instant createdAt = Instant.now();
}
