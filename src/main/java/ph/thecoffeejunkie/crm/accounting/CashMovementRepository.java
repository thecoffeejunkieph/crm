package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface CashMovementRepository extends JpaRepository<CashMovement, Long> {

    List<CashMovement> findBySourceTypeAndSourceIdAndReversesIdIsNullAndReversedByIsNull(SourceType t, long id);

    boolean existsBySourceTypeAndSourceIdAndDirectionAndReversesIdIsNullAndReversedByIsNull(
            SourceType t, long id, Direction d);
}
