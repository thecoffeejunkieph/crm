package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.jpa.repository.JpaRepository;

interface CashTransferRepository extends JpaRepository<CashTransfer, Long> {
}
