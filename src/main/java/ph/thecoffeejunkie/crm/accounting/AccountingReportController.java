package ph.thecoffeejunkie.crm.accounting;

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
import java.time.YearMonth;

/** Reports: ADMIN and ACCOUNTANT (SecurityConfig). */
@RestController
@RequestMapping("/api/accounting/reports")
class AccountingReportController {

    private final ProfitAndLossQueries pnl;
    private final CurrentActor actor;

    AccountingReportController(ProfitAndLossQueries pnl, CurrentActor actor) {
        this.pnl = pnl;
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
        String csv = pnl.csv(month);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("pnl-" + month + ".csv").build().toString())
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
