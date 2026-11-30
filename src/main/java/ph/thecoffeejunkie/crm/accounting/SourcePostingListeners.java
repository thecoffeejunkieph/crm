package ph.thecoffeejunkie.crm.accounting;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ph.thecoffeejunkie.crm.insights.AdSpendCleared;
import ph.thecoffeejunkie.crm.insights.AdSpendSaved;
import ph.thecoffeejunkie.crm.purchasing.SupplierPaymentDeleted;
import ph.thecoffeejunkie.crm.purchasing.SupplierPaymentRecorded;
import ph.thecoffeejunkie.crm.sales.PaymentVerified;
import ph.thecoffeejunkie.crm.sales.RefundPaid;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Posts other modules' money events into the cash book, in the publisher's own transaction. */
@Component
class SourcePostingListeners {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final CashPosting posting;
    private final Periods periods;

    SourcePostingListeners(CashPosting posting, Periods periods) {
        this.posting = posting;
        this.periods = periods;
    }

    @EventListener
    void on(PaymentVerified e) {
        if (e.cashAmount().signum() == 0) {
            return; // all withholding: no cash moved
        }
        posting.post(new Posting(e.accountId(), e.receivedOn(), "receivedOn", Direction.IN, e.cashAmount(),
                Activity.OPERATING, CashLine.CUSTOMER_RECEIPTS, SourceType.CUSTOMER_PAYMENT, e.paymentId(),
                "Payment for " + e.orderNumber()));
    }

    @EventListener
    void on(RefundPaid e) {
        posting.post(new Posting(e.accountId(), e.paidOn(), "paidOn", Direction.OUT, e.amount(),
                Activity.OPERATING, CashLine.REFUNDS, SourceType.REFUND, e.refundId(),
                "Refund " + e.creditMemoNo()));
    }

    @EventListener
    void on(SupplierPaymentRecorded e) {
        posting.post(new Posting(e.accountId(), e.paidOn(), "paidOn", Direction.OUT, e.amount(),
                Activity.OPERATING, CashLine.SUPPLIER_PAYMENTS, SourceType.SUPPLIER_PAYMENT, e.paymentId(),
                "Payment to " + e.supplierCode()));
    }

    @EventListener
    void on(SupplierPaymentDeleted e) {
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
