package ph.thecoffeejunkie.crm.accounting;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ph.thecoffeejunkie.crm.sales.PaymentVerified;
import ph.thecoffeejunkie.crm.sales.RefundPaid;

/** Posts other modules' money events into the cash book, in the publisher's own transaction. */
@Component
class SourcePostingListeners {

    private final CashPosting posting;

    SourcePostingListeners(CashPosting posting) {
        this.posting = posting;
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
}
