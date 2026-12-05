package ph.thecoffeejunkie.crm.accounting;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.insights.AdSpendCleared;
import ph.thecoffeejunkie.crm.insights.AdSpendSaved;
import ph.thecoffeejunkie.crm.purchasing.SupplierPaymentDeleted;
import ph.thecoffeejunkie.crm.purchasing.SupplierPaymentRecorded;
import ph.thecoffeejunkie.crm.sales.PaymentVerified;
import ph.thecoffeejunkie.crm.sales.RefundPaid;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Posts other modules' money events into the cash book, in the publisher's own transaction. */
@Component
class SourcePostingListeners {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final CashPosting posting;
    private final Periods periods;
    private final CashAccountRepository accounts;
    private final AuditLog audit;
    private final JdbcTemplate jdbc;

    SourcePostingListeners(CashPosting posting, Periods periods, CashAccountRepository accounts, AuditLog audit,
                           JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.posting = posting;
        this.periods = periods;
        this.accounts = accounts;
        this.audit = audit;
    }

    /** Money that moved before the account opened is already inside its opening balance: audit it, don't post it. */
    private boolean countedInOpening(long accountId, LocalDate on, SourceType source, long sourceId,
                                     String entityType, long entityId, String verb) {
        CashAccount a = accounts.findById(accountId).orElse(null);
        if (a == null || a.archivedAt != null || !on.isBefore(a.openingDate)) {
            return false;
        }
        jdbc.update("insert into cash_not_posted (source_type, source_id, account_id, occurred_on) values (?, ?, ?, ?)",
                source.name(), sourceId, accountId, on);
        audit.record(AuditAction.CASH_NOT_POSTED, entityType, entityId, verb + " " + on + ", before " + a.name
                + " opened on " + a.openingDate + ": counted in its opening balance, not posted.", null);
        return true;
    }

    @EventListener
    void on(PaymentVerified e) {
        if (e.cashAmount().signum() == 0) {
            return; // all withholding: no cash moved
        }
        if (countedInOpening(e.accountId(), e.receivedOn(), SourceType.CUSTOMER_PAYMENT, e.paymentId(), "ORDER", e.orderId(), "Received")) {
            return;
        }
        posting.post(new Posting(e.accountId(), e.receivedOn(), "receivedOn", Direction.IN, e.cashAmount(),
                Activity.OPERATING, CashLine.CUSTOMER_RECEIPTS, SourceType.CUSTOMER_PAYMENT, e.paymentId(),
                "Payment for " + e.orderNumber()));
    }

    @EventListener
    void on(RefundPaid e) {
        if (countedInOpening(e.accountId(), e.paidOn(), SourceType.REFUND, e.refundId(), "ORDER", e.orderId(), "Paid")) {
            return;
        }
        posting.post(new Posting(e.accountId(), e.paidOn(), "paidOn", Direction.OUT, e.amount(),
                Activity.OPERATING, CashLine.REFUNDS, SourceType.REFUND, e.refundId(),
                "Refund " + e.creditMemoNo()));
    }

    @EventListener
    void on(SupplierPaymentRecorded e) {
        if (countedInOpening(e.accountId(), e.paidOn(), SourceType.SUPPLIER_PAYMENT, e.paymentId(), "SUPPLIER_PAYMENT", e.paymentId(), "Paid")) {
            return;
        }
        posting.post(new Posting(e.accountId(), e.paidOn(), "paidOn", Direction.OUT, e.amount(),
                Activity.OPERATING, CashLine.SUPPLIER_PAYMENTS, SourceType.SUPPLIER_PAYMENT, e.paymentId(),
                "Payment to " + e.supplierCode()));
    }

    @EventListener
    void on(SupplierPaymentDeleted e) {
        jdbc.update("delete from cash_not_posted where source_type = 'SUPPLIER_PAYMENT' and source_id = ?", e.paymentId());
        posting.reverse(SourceType.SUPPLIER_PAYMENT, e.paymentId());
    }

    @EventListener
    void on(AdSpendSaved e) {
        periods.requireOpen(e.month().atEndOfMonth(), "month"); // zero keeps the row but still moves the P&L
        posting.reverse(SourceType.AD_SPEND, e.adSpendId());
        if (e.amount().signum() > 0) {
            posting.post(new Posting(e.accountId(), e.month().atEndOfMonth(), "month", Direction.OUT, e.amount(),
                    Activity.OPERATING, CashLine.ADVERTISING, SourceType.AD_SPEND, e.adSpendId(),
                    "Ad spend " + e.sourceName() + " " + e.month().format(MONTH)));
        }
    }

    @EventListener
    void on(AdSpendCleared e) {
        periods.requireOpen(e.month().atEndOfMonth(), "month");
        posting.reverse(SourceType.AD_SPEND, e.adSpendId());
    }
}
