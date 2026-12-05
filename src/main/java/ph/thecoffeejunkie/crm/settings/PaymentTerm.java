package ph.thecoffeejunkie.crm.settings;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/** An admin-managed payment term: a name and the days until an invoice is due. */
@Entity
@Table(name = "payment_term")
class PaymentTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String name;
    int days;
    Instant archivedAt;
    @Version
    long version;
}
