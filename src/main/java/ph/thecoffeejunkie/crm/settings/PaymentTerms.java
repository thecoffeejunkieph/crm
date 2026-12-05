package ph.thecoffeejunkie.crm.settings;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.audit.AuditAction;
import ph.thecoffeejunkie.crm.audit.AuditChanges;
import ph.thecoffeejunkie.crm.audit.AuditLog;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The payment-term list: Settings manages it, customers and orders point at it. */
@Service
public class PaymentTerms {

    private static final String ENTITY = "PAYMENT_TERM";

    private final PaymentTermRepository repo;
    private final AuditLog audit;

    PaymentTerms(PaymentTermRepository repo, AuditLog audit) {
        this.repo = repo;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<PaymentTermResponse> list(boolean includeArchived) {
        return (includeArchived ? repo.findAllByOrderByIdAsc() : repo.findByArchivedAtIsNullOrderByIdAsc())
                .stream().map(PaymentTerms::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PaymentTermResponse get(long id) {
        return toResponse(find(id));
    }

    /** A term a record may newly point at: unknown is 404, archived is refused. */
    @Transactional(readOnly = true)
    public PaymentTermResponse requireActive(long id) {
        PaymentTerm t = find(id);
        if (t.archivedAt != null) {
            throw new DomainException(ErrorCode.PAYMENT_TERM_ARCHIVED, "That payment term is archived. Choose another.");
        }
        return toResponse(t);
    }

    @Transactional(readOnly = true)
    public Map<Long, PaymentTermResponse> byIds(Collection<Long> ids) {
        Set<Long> distinct = new HashSet<>(ids);
        distinct.remove(null);
        return distinct.isEmpty() ? Map.of() : repo.findAllById(distinct).stream()
                .collect(Collectors.toMap(t -> t.id, PaymentTerms::toResponse));
    }

    /** The lowest active id; the seeded "Due on Receipt" unless an admin archived it. */
    @Transactional(readOnly = true)
    public long defaultId() {
        return repo.findByArchivedAtIsNullOrderByIdAsc().stream().findFirst().map(t -> t.id)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "There are no active payment terms."));
    }

    @Transactional(readOnly = true)
    public Optional<Long> idByName(String name) {
        return name == null ? Optional.empty() : repo.findByNameIgnoreCase(name.trim()).map(t -> t.id);
    }

    @Transactional
    PaymentTermResponse add(PaymentTermRequest req) {
        requireFree(req.name(), null);
        PaymentTerm t = new PaymentTerm();
        t.name = req.name();
        t.days = req.days();
        save(t);
        audit.record(AuditAction.PAYMENT_TERM_SAVED, ENTITY, t.id, "Added payment term " + t.name, null);
        return toResponse(t);
    }

    @Transactional
    PaymentTermResponse update(long id, PaymentTermRequest req) {
        PaymentTerm t = find(id);
        if (req.version() == null || req.version() != t.version) {
            throw new DomainException(ErrorCode.STALE_VERSION, "This record was changed by someone else. Reload and retry.");
        }
        requireFree(req.name(), id);
        AuditChanges changes = AuditChanges.diff().field("name", t.name, req.name()).field("days", t.days, req.days());
        t.name = req.name();
        t.days = req.days();
        save(t);
        audit.record(AuditAction.PAYMENT_TERM_SAVED, ENTITY, id, "Saved payment term " + t.name, changes);
        return toResponse(t);
    }

    @Transactional
    PaymentTermResponse setArchived(long id, boolean archived) {
        PaymentTerm t = find(id);
        if ((t.archivedAt != null) != archived) {
            t.archivedAt = archived ? Instant.now() : null;
            save(t);
            audit.record(archived ? AuditAction.ARCHIVED : AuditAction.UPDATED, ENTITY, id,
                    (archived ? "Archived" : "Restored") + " payment term " + t.name, null);
        }
        return toResponse(t);
    }

    private PaymentTerm find(long id) {
        return repo.findById(id).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND,
                "That payment term doesn't exist."));
    }

    private void requireFree(String name, Long self) {
        repo.findByNameIgnoreCase(name).filter(t -> !t.id.equals(self)).ifPresent(t -> {
            throw exists();
        });
    }

    /** The unique index is the last word when two admins add the same name at once. */
    private void save(PaymentTerm t) {
        try {
            repo.saveAndFlush(t);
        } catch (DataIntegrityViolationException e) {
            throw exists();
        }
    }

    private static DomainException exists() {
        return new DomainException(ErrorCode.PAYMENT_TERM_EXISTS, "That payment term already exists.");
    }

    private static PaymentTermResponse toResponse(PaymentTerm t) {
        return new PaymentTermResponse(t.id, t.name, t.days, t.archivedAt != null, t.version);
    }
}
