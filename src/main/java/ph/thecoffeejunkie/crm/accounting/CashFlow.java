package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record CashFlow(LocalDate from, LocalDate to, boolean closed, BigDecimal opening, List<CashFlowRow> operating,
                List<CashFlowRow> investing, List<CashFlowRow> financing, BigDecimal netChange, BigDecimal closing,
                List<AccountFlow> accounts) {
}
