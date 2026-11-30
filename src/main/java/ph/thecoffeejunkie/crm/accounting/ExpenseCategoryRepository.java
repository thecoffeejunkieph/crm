package ph.thecoffeejunkie.crm.accounting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, Long> {

    List<ExpenseCategory> findAllByOrderBySectionAscNameAsc();

    boolean existsByNameAndIdNot(String name, long id);

    boolean existsByName(String name);
}
