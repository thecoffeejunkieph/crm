package ph.thecoffeejunkie.crm.accounting;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ph.thecoffeejunkie.crm.shared.CurrentActor;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;

/** Reports: ADMIN and ACCOUNTANT (SecurityConfig). */
@RestController
@RequestMapping("/api/accounting/reports")
class AccountingReportController {

    private final ProfitAndLossQueries pnl;
    private final CashFlowQueries cashFlow;
    private final CurrentActor actor;

    AccountingReportController(ProfitAndLossQueries pnl, CashFlowQueries cashFlow, CurrentActor actor) {
        this.pnl = pnl;
        this.cashFlow = cashFlow;
        this.actor = actor;
    }

    @GetMapping("/pnl")
    ProfitAndLoss profitAndLoss(@RequestParam YearMonth month) {
        Books.requireBooks(actor.scope());
        return pnl.report(month);
    }

    @GetMapping("/pnl.csv")
    ResponseEntity<byte[]> profitAndLossCsv(@RequestParam YearMonth month) {
        Books.requireBooks(actor.scope());
        return csv(pnl.csv(month), "pnl-" + month + ".csv");
    }

    @GetMapping("/cash-flow")
    CashFlow cashFlow(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Books.requireBooks(actor.scope());
        return cashFlow.report(from, to);
    }

    @GetMapping("/cash-flow.csv")
    ResponseEntity<byte[]> cashFlowCsv(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Books.requireBooks(actor.scope());
        return csv(cashFlow.csv(from, to), "cash-flow-" + from + "-" + to + ".csv");
    }

    static ResponseEntity<byte[]> csv(String body, String filename) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}
