package ph.thecoffeejunkie.crm.sales;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ph.thecoffeejunkie.crm.approvals.Approvals;
import ph.thecoffeejunkie.crm.approvals.CreateApprovalRequest;
import ph.thecoffeejunkie.crm.approvals.RequiredApproval;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.catalog.Catalog;
import ph.thecoffeejunkie.crm.catalog.ProductInfo;
import ph.thecoffeejunkie.crm.customers.Customers;
import ph.thecoffeejunkie.crm.fulfilment.DeliverySummary;
import ph.thecoffeejunkie.crm.fulfilment.Fulfilment;
import ph.thecoffeejunkie.crm.identity.Users;
import ph.thecoffeejunkie.crm.notifications.NotificationType;
import ph.thecoffeejunkie.crm.notifications.Notifications;
import ph.thecoffeejunkie.crm.settings.PaymentTermResponse;
import ph.thecoffeejunkie.crm.settings.PaymentTerms;
import ph.thecoffeejunkie.crm.shared.PdfFile;
import ph.thecoffeejunkie.crm.shared.ContactPrincipal;
import ph.thecoffeejunkie.crm.shared.CurrentActor;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;
import ph.thecoffeejunkie.crm.shared.PageQuery;
import ph.thecoffeejunkie.crm.shared.SortRequest;
import ph.thecoffeejunkie.crm.shared.PageResponse;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The contact's own company's orders, QUOTED or later (spec §5). Everything else is 404. */
@Service
class PortalOrderService {

    private static final Set<String> SORTABLE = Set.of("number", "total", "updatedAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "updatedAt");

    private final SalesOrderRepository repo;
    private final OrderService orders;
    private final PaymentService payments;
    private final PaymentRepository paymentRepo;
    private final InvoiceRepository invoices;
    private final InvoiceDocument invoiceDocument;
    private final QuoteDocument quoteDocument;
    private final Approvals approvals;
    private final Notifications notifications;
    private final AuditLog audit;
    private final CurrentActor actor;
    private final Clock clock;
    private final Fulfilment fulfilment;
    private final Users users;
    private final RefundRepository refunds;
    private final CreditMemoDocument creditMemo;
    private final ApplicationEventPublisher events;
    private final Catalog catalog;
    private final Customers customers;
    private final Statements statements;
    private final PaymentTerms paymentTerms;

    PortalOrderService(SalesOrderRepository repo, OrderService orders, PaymentService payments,
                       PaymentRepository paymentRepo, InvoiceRepository invoices, InvoiceDocument invoiceDocument,
                       QuoteDocument quoteDocument, Approvals approvals, Notifications notifications, AuditLog audit,
                       CurrentActor actor, Clock clock, Fulfilment fulfilment, Users users,
                       RefundRepository refunds, CreditMemoDocument creditMemo,
                       ApplicationEventPublisher events, Catalog catalog, Customers customers,
                       Statements statements, PaymentTerms paymentTerms) {
        this.paymentTerms = paymentTerms;
        this.statements = statements;
        this.catalog = catalog;
        this.customers = customers;
        this.events = events;
        this.refunds = refunds;
        this.creditMemo = creditMemo;
        this.users = users;
        this.fulfilment = fulfilment;
        this.repo = repo;
        this.orders = orders;
        this.payments = payments;
        this.paymentRepo = paymentRepo;
        this.invoices = invoices;
        this.invoiceDocument = invoiceDocument;
        this.quoteDocument = quoteDocument;
        this.approvals = approvals;
        this.notifications = notifications;
        this.audit = audit;
        this.actor = actor;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    PageResponse<PortalOrderSummary> list(PageQuery page) {
        ContactPrincipal c = contact();
        LocalDate today = SalesTime.today(clock);
        Specification<SalesOrder> spec = Specification.allOf(
                (r, q, cb) -> cb.equal(r.get("customerId"), c.customerId()),
                (r, q, cb) -> cb.and(cb.notEqual(r.get("status"), OrderStatus.DRAFT),
                        cb.or(cb.notEqual(r.get("status"), OrderStatus.CANCELLED), cb.isNotNull(r.get("quotedAt")))));
        var sort = SortRequest.<SalesOrder>of(page, SORTABLE, Map.of(), OrderService.SORT_EXPRS, DEFAULT_SORT);
        return PageResponse.of(repo.findAll(spec.and(sort.orderSpec()), sort.pageable()).map(o ->
                new PortalOrderSummary(o.id, o.number, o.status, OrderService.paymentStatus(o, today), o.total,
                        o.balance(), o.quoteValidUntil, o.quotedAt)));
    }

    @Transactional(readOnly = true)
    PortalOrderResponse get(long id) {
        return toResponse(visible(contact(), id));
    }

    /**
     * The contact accepts the version they saw (stale → 409). Then confirm as SYSTEM; if approvals are missing the
     * order stays QUOTED with customerAcceptedAt set, and one request per missing approval is filed for the rep.
     */
    @Transactional
    PortalOrderResponse accept(long id, TransitionRequest req) {
        ContactPrincipal c = contact();
        SalesOrder o = visibleForUpdate(c, id);
        OrderService.requireVersion(o, req.version());
        OrderStateMachine.require(o.status, OrderAction.ACCEPT);
        if (OrderService.quoteExpired(o, SalesTime.today(clock))) {
            throw new DomainException(ErrorCode.QUOTE_EXPIRED, "This quote has expired. Ask us for a new one.");
        }
        if (o.customerAcceptedAt != null) {
            throw new DomainException(ErrorCode.INVALID_STATE, "You already accepted this quote.");
        }
        o.customerAcceptedAt = Instant.now();
        o.updatedAt = o.customerAcceptedAt;
        repo.saveAndFlush(o);
        audit.record(AuditAction.QUOTE_ACCEPTED, OrderService.ENTITY, id, "Customer accepted quote " + o.number, null);
        List<RequiredApproval> missing = orders.confirmAsSystem(id);
        events.publishEvent(new QuoteClosed(id, "accepted")); // the customer answered, even if approvals are pending
        long rep = rep(o);
        for (RequiredApproval r : missing) {
            approvals.requestOnBehalf(new CreateApprovalRequest(r.type(), r.subjectType(), r.subjectId(),
                    r.subjectVersion(), r.requestedValue(), "Customer accepted via portal"), rep);
        }
        notifications.toUser(rep, NotificationType.QUOTE_ACCEPTED, OrderService.ENTITY, id,
                "Quote " + o.number + " accepted", missing.isEmpty() ? "The order is confirmed."
                        : "The customer accepted; awaiting approval.");
        return toResponse(o);
    }

    @Transactional
    void decline(long id, DeclineRequest req) {
        ContactPrincipal c = contact();
        SalesOrder o = visibleForUpdate(c, id);
        OrderService.requireVersion(o, req.version());
        OrderStateMachine.require(o.status, OrderAction.DECLINE);
        o.status = OrderStatus.DRAFT;
        o.customerAcceptedAt = null;
        o.updatedAt = Instant.now();
        repo.saveAndFlush(o);
        String reason = req.reason() == null || req.reason().isBlank() ? "no reason given" : req.reason().trim();
        audit.record(AuditAction.QUOTE_DECLINED, OrderService.ENTITY, id,
                "Customer declined quote " + o.number + ": " + reason, null);
        events.publishEvent(new QuoteClosed(id, "declined"));
        List<Long> told = new ArrayList<>(users.activeIdsWithRole(Role.ADMIN));
        told.add(rep(o));
        notifications.toUsers(told, NotificationType.QUOTE_DECLINED, OrderService.ENTITY, id,
                "Quote " + o.number + " declined", reason);
    }

    @Transactional
    PortalPaymentResponse submitPayment(long id, PaymentRequest req, MultipartFile proof) {
        ContactPrincipal c = contact();
        SalesOrder o = visibleForUpdate(c, id);
        Payment p = payments.submitFromPortal(c.contactId(), o, req, proof);
        payments.submitted(o, p);
        notifications.toUser(rep(o), NotificationType.PAYMENT_SUBMITTED, OrderService.ENTITY, id,
                "Payment submitted for " + o.number, "Verify " + p.amount().toPlainString() + " (" + p.method + ")");
        return toResponse(p, c);
    }

    /** Only on a payment this contact submitted. */
    @Transactional
    PortalPaymentResponse attach2307(long paymentId, MultipartFile file) {
        ContactPrincipal c = contact();
        Payment p = paymentRepo.findById(paymentId)
                .filter(x -> PaymentService.CONTACT.equals(x.submittedByType) && x.submittedById == c.contactId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Payment not found"));
        SalesOrder o = visibleForUpdate(c, p.orderId);
        payments.attach2307(p, o, file);
        return toResponse(p, c);
    }

    @Transactional(readOnly = true)
    List<PortalPaymentResponse> payments(long id) {
        ContactPrincipal c = contact();
        SalesOrder o = visible(c, id);
        return paymentRepo.findByOrderIdOrderByIdDesc(o.id).stream().map(p -> toResponse(p, c)).toList();
    }

    @Transactional(readOnly = true)
    List<PortalRefundResponse> refunds(long id) {
        SalesOrder o = visible(contact(), id);
        return refunds.findByOrderIdOrderByIdDesc(o.id).stream().filter(r -> r.status == RefundStatus.PAID)
                .map(r -> new PortalRefundResponse(r.id, r.amount, r.paidOn, r.creditMemoNo)).toList();
    }

    @Transactional(readOnly = true)
    PageResponse<PortalProduct> products(String q, PageQuery page) {
        contact();
        PageResponse<ProductInfo> p = catalog.active(q, page);
        return new PageResponse<>(p.pageNumber(), p.pageSize(), p.totalPages(), p.totalElements(),
                p.content().stream().map(x -> PortalProduct.of(x, null)).toList());
    }

    /** "Order again": the order's lines whose products are still active, with their quantities. */
    @Transactional(readOnly = true)
    List<PortalProduct> reorderLines(long id) {
        SalesOrder o = visible(contact(), id);
        Map<Long, ProductInfo> info = catalog.info(o.lines.stream().map(l -> l.productId).toList());
        return o.lines.stream().map(l -> info.get(l.productId)).filter(p -> p != null && !p.archived())
                .map(p -> PortalProduct.of(p, o.lines.stream().filter(l -> l.productId.equals(p.id()))
                        .map(l -> l.qty).reduce(BigDecimal.ZERO, BigDecimal::add)))
                .distinct().toList();
    }

    /** A DRAFT for staff to price; the customer sees it once the quote is sent (spec 2026-11-22). */
    @Transactional
    PortalQuoteRequestResponse requestQuote(PortalQuoteRequest req) {
        ContactPrincipal c = contact();
        Long rep = customers.salesProfile(c.customerId()).assignedRepId();
        List<Long> admins = users.activeIdsWithRole(Role.ADMIN);
        long createdBy = rep != null ? rep : admins.stream().findFirst()
                .orElseThrow(() -> new DomainException(ErrorCode.INVALID_STATE, "No one can take this request yet."));
        String note = "Requested via portal by " + c.displayName() + "."
                + (req.notes() == null || req.notes().isBlank() ? "" : "\n" + req.notes().trim());
        SalesOrder o = orders.requestFromPortal(c.customerId(), createdBy, req.lines().stream()
                .map(l -> new LineRequest(null, l.productId(), l.qty(), null, null, null)).toList(), note, req.addressId());
        notifications.toUsers(rep != null ? List.of(rep) : admins, NotificationType.QUOTE_REQUESTED,
                OrderService.ENTITY, o.id, "Quote requested: " + o.number,
                c.displayName() + " asked for a quote. Price it and send.");
        return new PortalQuoteRequestResponse(o.number);
    }

    @Transactional(readOnly = true)
    PdfFile statementPdf() {
        return statements.pdf(contact().customerId());
    }

    @Transactional(readOnly = true)
    PdfFile quotePdf(long id) {
        SalesOrder o = visible(contact(), id);
        return new PdfFile(o.number + ".pdf", quoteDocument.render(o));
    }

    @Transactional(readOnly = true)
    PdfFile invoicePdf(long invoiceId) {
        ContactPrincipal c = contact();
        Invoice i = invoices.findById(invoiceId).filter(x -> repo.findById(x.orderId)
                        .filter(o -> isVisible(c, o)).isPresent())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Invoice not found"));
        return new PdfFile(i.number + ".pdf", invoiceDocument.render(i));
    }

    /** Only a PAID refund on one of this contact's visible orders; the order id in the path must match. */
    @Transactional(readOnly = true)
    PdfFile creditMemoPdf(long orderId, long refundId) {
        SalesOrder o = visible(contact(), orderId);
        Refund r = refunds.findById(refundId).filter(x -> x.orderId.equals(o.id))
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Credit memo not found"));
        return creditMemo.render(r, o);
    }

    private ContactPrincipal contact() {
        return actor.contact().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHORIZED, "Login required"));
    }

    /** QUOTED or later: a draft cancelled before it was ever sent stays internal. */
    private static boolean isVisible(ContactPrincipal c, SalesOrder o) {
        return o.customerId == c.customerId() && o.status != OrderStatus.DRAFT
                && (o.status != OrderStatus.CANCELLED || o.quotedAt != null);
    }

    private SalesOrder visible(ContactPrincipal c, long id) {
        return repo.findById(id).filter(o -> isVisible(c, o)).orElseThrow(OrderService::notFound);
    }

    private SalesOrder visibleForUpdate(ContactPrincipal c, long id) {
        return repo.findByIdForUpdate(id).filter(o -> isVisible(c, o)).orElseThrow(OrderService::notFound);
    }

    private static long rep(SalesOrder o) {
        return o.repId != null ? o.repId : o.createdBy;
    }

    private PortalOrderResponse toResponse(SalesOrder o) {
        LocalDate today = SalesTime.today(clock);
        boolean expired = OrderService.quoteExpired(o, today);
        InvoiceSummary invoice = invoices.findByOrderIdAndStatus(o.id, InvoiceStatus.ISSUED)
                .map(Invoice::toSummary).orElse(null);
        DeliverySummary d = fulfilment.forOrder(o.id).orElse(null);
        PaymentTermResponse term = paymentTerms.get(o.paymentTermId);
        return new PortalOrderResponse(o.id, o.number, o.status, OrderService.paymentStatus(o, today),
                o.quoteValidUntil, expired, o.status == OrderStatus.QUOTED && !expired && o.customerAcceptedAt == null,
                term.id(), term.name(), term.days(), o.shippingFee, o.terms,
                o.lines.stream().map(l -> new PortalLine(l.description, l.unit, l.qty, l.unitPrice, l.discountPct,
                        l.lineTotal)).toList(),
                TotalsResponse.of(o.totals()), o.settledAmount, o.balance(), invoice, o.customerAcceptedAt, o.version,
                deliveryStatus(d), d == null ? null : d.deliveredAt(), o.discountAmount, o.withholdingPct, o.withholdingAmount(),
                o.total.subtract(o.withholdingAmount()), o.refundedAmount,
                RefundBadge.of(o.refundedAmount, refunds.cashCollected(o.id)));
    }

    /** Where the delivery is; never the proof photo. */
    private static PortalDeliveryStatus deliveryStatus(DeliverySummary d) {
        if (d == null) {
            return null;
        }
        return switch (d.status()) {
            case PICKING -> PortalDeliveryStatus.PREPARING;
            case DISPATCHED -> PortalDeliveryStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> PortalDeliveryStatus.DELIVERED;
            case CANCELLED -> null;
        };
    }

    private static PortalPaymentResponse toResponse(Payment p, ContactPrincipal c) {
        boolean mine = PaymentService.CONTACT.equals(p.submittedByType) && Objects.equals(p.submittedById, c.contactId());
        return new PortalPaymentResponse(p.id, p.status, p.method, p.cashAmount, p.withholdingAmount, p.receivedOn,
                p.reference, p.rejectReason, p.form2307Key != null, mine);
    }
}
