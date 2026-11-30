package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

interface CashAccountRepository extends JpaRepository<CashAccount, Long> {

    List<CashAccount> findAllByOrderByNameAsc();

    List<CashAccount> findByArchivedAtIsNullOrderByNameAsc();

    boolean existsByNameAndIdNot(String name, long id);

    boolean existsByName(String name);

    @Query(value = "select count(*) > 0 from cash_movement where account_id = ?1", nativeQuery = true)
    boolean hasMovements(long accountId);
}
