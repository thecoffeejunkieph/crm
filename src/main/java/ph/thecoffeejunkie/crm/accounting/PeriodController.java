package ph.thecoffeejunkie.crm.accounting;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ph.thecoffeejunkie.crm.shared.CurrentActor;

import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.List;

/** Periods: ADMIN and ACCOUNTANT (SecurityConfig); reopen is further limited to ADMIN in {@link Periods}. */
@RestController
@RequestMapping("/api/accounting/periods")
class PeriodController {

    private final Periods periods;
    private final CurrentActor actor;

    PeriodController(Periods periods, CurrentActor actor) {
        this.periods = periods;
        this.actor = actor;
    }

    @GetMapping
    List<PeriodResponse> list(@RequestParam int year) {
        return periods.list(actor.scope(), year);
    }

    @PostMapping("/{month}/close")
    PeriodResponse close(@PathVariable String month) {
        return periods.close(actor.scope(), parse(month));
    }

    @PostMapping("/{month}/reopen")
    PeriodResponse reopen(@PathVariable String month, @RequestBody ReopenRequest req) {
        Periods.requireAdmin(actor.scope()); // before parsing, so a non-admin never learns about the month
        return periods.reopen(actor.scope(), parse(month), req.reason());
    }

    private static YearMonth parse(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeException e) {
            throw Periods.invalid("month", "Use the form yyyy-MM.");
        }
    }
}
