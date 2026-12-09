package ph.thecoffeejunkie.crm.settings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface ShippingMethodRepository extends JpaRepository<ShippingMethod, Long> {

    Optional<ShippingMethod> findByNameIgnoreCase(String name);

    List<ShippingMethod> findAllByOrderByIdAsc();

    List<ShippingMethod> findByArchivedAtIsNullOrderByIdAsc();
}
