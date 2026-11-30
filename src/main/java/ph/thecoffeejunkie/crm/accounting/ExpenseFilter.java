package ph.thecoffeejunkie.crm.accounting;

import java.time.YearMonth;

record ExpenseFilter(YearMonth month, Long categoryId, ExpenseStatus status, Long accountId) {
}
