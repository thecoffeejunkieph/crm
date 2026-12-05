package ph.thecoffeejunkie.crm.settings;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/** An admin-managed way of getting goods to a customer. */
@Entity
@Table(name = "shipping_method")
class ShippingMethod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String name;
    Instant archivedAt;
    @Version
    long version;
}
