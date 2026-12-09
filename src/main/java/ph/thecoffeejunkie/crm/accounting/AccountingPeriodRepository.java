package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface AccountingPeriodRepository extends JpaRepository<AccountingPeriod, Long> {

    Optional<AccountingPeriod> findByMonth(LocalDate month);

    List<AccountingPeriod> findByMonthBetween(LocalDate from, LocalDate to);
}
