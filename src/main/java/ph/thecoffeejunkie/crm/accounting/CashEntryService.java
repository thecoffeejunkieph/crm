package ph.thecoffeejunkie.crm.accounting;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Transfers between accounts and owner entries; each posts to the cash ledger in its own transaction. */
@Service
class CashEntryService {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");

    private final CashTransferRepository transfers;
    private final OwnerEntryRepository entries;
    private final CashAccountRepository accounts;
    private final CashPosting posting;
    private final AuditLog audit;
    private final CurrentActor actor;
    private final Clock clock;

    CashEntryService(CashTransferRepository transfers, OwnerEntryRepository entries, CashAccountRepository accounts,
                     CashPosting posting, AuditLog audit, CurrentActor actor, Clock clock) {
        this.transfers = transfers;
        this.entries = entries;
        this.accounts = accounts;
        this.posting = posting;
        this.audit = audit;
        this.actor = actor;
        this.clock = clock;
    }

    @Transactional
    CashEntryResponse transfer(CashTransferRequest req) {
        Books.requireBooks(actor.scope());
        if (req.fromAccountId().equals(req.toAccountId())) {
            throw Periods.invalid("toAccountId", "Pick a different account to transfer to.");
        }
        CashAccount from = accounts.findById(req.fromAccountId())
                .orElseThrow(() -> Periods.invalid("fromAccountId", "Pick an active account."));
        CashAccount to = accounts.findById(req.toAccountId())
                .orElseThrow(() -> Periods.invalid("toAccountId", "Pick an active account."));
        CashTransfer t = new CashTransfer();
        t.fromAccountId = from.id;
        t.toAccountId = to.id;
        t.amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        t.transferredOn = req.transferredOn();
        t.reference = req.reference();
        t.notes = req.notes();
        t.createdBy = actor.staff().map(s -> s.userId()).orElse(null);
        transfers.saveAndFlush(t);
        String what = "Transfer " + from.name + " → " + to.name;
        posting.post(new Posting(from.id, t.transferredOn, "transferredOn", Direction.OUT, t.amount, Activity.TRANSFER,
                CashLine.TRANSFER, SourceType.TRANSFER, t.id, what));
        posting.post(new Posting(to.id, t.transferredOn, "transferredOn", Direction.IN, t.amount, Activity.TRANSFER,
                CashLine.TRANSFER, SourceType.TRANSFER, t.id, what));
        audit.record(AuditAction.CREATED, "CASH_TRANSFER", t.id, what + " " + t.amount, null);
        return toResponse(t);
    }

    @Transactional
    CashEntryResponse voidTransfer(long id, VoidRequest req) {
        Books.requireBooks(actor.scope());
        CashTransfer t = transfers.findById(id)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Transfer not found"));
        if (t.voidedOn != null) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Already voided.");
        }
        posting.reverse(SourceType.TRANSFER, id);
        t.voidedOn = today();
        transfers.saveAndFlush(t);
        audit.record(AuditAction.VOIDED, "CASH_TRANSFER", id, "Voided transfer: " + req.reason().trim(), null);
        return toResponse(t);
    }

    @Transactional
    CashEntryResponse ownerEntry(OwnerEntryRequest req) {
        Books.requireBooks(actor.scope());
        OwnerEntry e = new OwnerEntry();
        e.kind = req.kind();
        e.accountId = req.accountId();
        e.amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        e.entryDate = req.entryDate();
        e.notes = req.notes();
        e.createdBy = actor.staff().map(s -> s.userId()).orElse(null);
        entries.saveAndFlush(e);
        String what = e.kind.label + (e.notes == null || e.notes.isBlank() ? "" : ": " + e.notes.trim());
        posting.post(new Posting(e.accountId, e.entryDate, "entryDate", e.kind.direction, e.amount, e.kind.activity,
                e.kind.line, SourceType.OWNER_ENTRY, e.id, what));
        audit.record(AuditAction.CREATED, "OWNER_ENTRY", e.id, what + " " + e.amount, null);
        return toResponse(e);
    }

    @Transactional
    CashEntryResponse voidOwnerEntry(long id, VoidRequest req) {
        Books.requireBooks(actor.scope());
        OwnerEntry e = entries.findById(id)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Owner entry not found"));
        if (e.voidedOn != null) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Already voided.");
        }
        posting.reverse(SourceType.OWNER_ENTRY, id);
        e.voidedOn = today();
        entries.saveAndFlush(e);
        audit.record(AuditAction.VOIDED, "OWNER_ENTRY", id, "Voided owner entry: " + req.reason().trim(), null);
        return toResponse(e);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(MANILA));
    }

    private static CashEntryResponse toResponse(CashTransfer t) {
        return new CashEntryResponse(t.id, t.fromAccountId, t.toAccountId, null, null, t.amount, t.transferredOn,
                t.reference, t.notes, t.voidedOn);
    }

    private static CashEntryResponse toResponse(OwnerEntry e) {
        return new CashEntryResponse(e.id, null, null, e.kind, e.accountId, e.amount, e.entryDate, null, e.notes,
                e.voidedOn);
    }
}
