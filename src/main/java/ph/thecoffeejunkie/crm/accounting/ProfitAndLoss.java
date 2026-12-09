package ph.thecoffeejunkie.crm.accounting;

import java.time.YearMonth;
import java.util.List;

record ProfitAndLoss(YearMonth month, boolean closed, List<PnlLine> lines, Warnings warnings) {

    /** Invoiced lines without a saved cost (left out of COGS), PENDING expenses dated in the month, month not closed. */
    record Warnings(int missingCostLines, int pendingExpenses, boolean monthOpen) {
    }
}
