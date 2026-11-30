package ph.thecoffeejunkie.crm.accounting;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** The one door every money source posts through; always joins the source's own transaction. */
@Service
public class CashPosting {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");

    private final CashMovementRepository movements;
    private final CashAccountRepository accounts;
    private final Periods periods;
    private final CurrentActor actor;
    private final Clock clock;

    CashPosting(CashMovementRepository movements, CashAccountRepository accounts, Periods periods,
                CurrentActor actor, Clock clock) {
        this.movements = movements;
        this.accounts = accounts;
        this.periods = periods;
        this.actor = actor;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long post(Posting p) {
        if (p.accountId() == null) {
            throw Periods.invalid("accountId", "Pick the account the money went through.");
        }
        CashAccount a = accounts.findById(p.accountId()).filter(x -> x.archivedAt == null)
                .orElseThrow(() -> Periods.invalid("accountId", "Pick an active account."));
        if (p.on().isBefore(a.openingDate)) {
            throw Periods.invalid(p.dateField(), "Cannot be before the account opened on " + a.openingDate + ".");
        }
        periods.requireOpen(p.on(), p.dateField());
        if (movements.existsBySourceTypeAndSourceIdAndDirectionAndReversesIdIsNullAndReversedByIsNull(
                p.sourceType(), p.sourceId(), p.direction())) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Already posted.");
        }
        CashMovement m = new CashMovement();
        m.accountId = p.accountId();
        m.occurredOn = p.on();
        m.direction = p.direction();
        m.amount = p.amount().setScale(2, RoundingMode.HALF_UP);
        m.activity = p.activity();
        m.line = p.line().name();
        m.sourceType = p.sourceType();
        m.sourceId = p.sourceId();
        m.description = p.description();
        m.createdBy = actor.staff().map(s -> s.userId()).orElse(null);
        return movements.saveAndFlush(m).id;
    }

    /** Writes the opposite of every live movement of the source, dated today; returns how many were reversed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int reverse(SourceType t, long sourceId) {
        var live = movements.findBySourceTypeAndSourceIdAndReversesIdIsNullAndReversedByIsNull(t, sourceId);
        if (live.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock.withZone(MANILA));
        periods.requireOpen(today, "date");
        for (CashMovement o : live) {
            CashMovement r = new CashMovement();
            r.accountId = o.accountId;
            r.occurredOn = today;
            r.direction = o.direction.opposite();
            r.amount = o.amount;
            r.activity = o.activity;
            r.line = o.line;
            r.sourceType = o.sourceType;
            r.sourceId = o.sourceId;
            r.description = "Reversal: " + (o.description == null ? "" : o.description);
            r.reversesId = o.id;
            r.createdBy = actor.staff().map(s -> s.userId()).orElse(null);
            movements.saveAndFlush(r);
            o.reversedBy = r.id;
            movements.saveAndFlush(o);
        }
        return live.size();
    }
}
