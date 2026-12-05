package ph.thecoffeejunkie.crm.settings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface PaymentTermRepository extends JpaRepository<PaymentTerm, Long> {

    Optional<PaymentTerm> findByNameIgnoreCase(String name);

    List<PaymentTerm> findAllByOrderByIdAsc();

    List<PaymentTerm> findByArchivedAtIsNullOrderByIdAsc();
}
