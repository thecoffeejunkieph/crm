package ph.thecoffeejunkie.crm.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "accounting_period")
class AccountingPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    LocalDate month;
    Instant closedAt;
    Long closedBy;
    Instant reopenedAt;
    Long reopenedBy;
    String reopenReason;
}
