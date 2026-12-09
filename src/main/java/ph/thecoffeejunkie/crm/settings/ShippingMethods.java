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

/** The shipping-method list: Settings manages it, customers, orders and deliveries point at it. */
@Service
public class ShippingMethods {

    private static final String ENTITY = "SHIPPING_METHOD";

    private final ShippingMethodRepository repo;
    private final AuditLog audit;

    ShippingMethods(ShippingMethodRepository repo, AuditLog audit) {
        this.repo = repo;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ShippingMethodResponse> list(boolean includeArchived) {
        return (includeArchived ? repo.findAllByOrderByIdAsc() : repo.findByArchivedAtIsNullOrderByIdAsc())
                .stream().map(ShippingMethods::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ShippingMethodResponse get(long id) {
        return toResponse(find(id));
    }

    /** A method a record may newly point at: unknown is 404, archived is refused. */
    @Transactional(readOnly = true)
    public ShippingMethodResponse requireActive(long id) {
        ShippingMethod m = find(id);
        if (m.archivedAt != null) {
            throw new DomainException(ErrorCode.SHIPPING_METHOD_ARCHIVED, "That shipping method is archived. Choose another.");
        }
        return toResponse(m);
    }

    @Transactional(readOnly = true)
    public Map<Long, String> names(Collection<Long> ids) {
        Set<Long> distinct = new HashSet<>(ids);
        distinct.remove(null);
        return distinct.isEmpty() ? Map.of() : repo.findAllById(distinct).stream()
                .collect(Collectors.toMap(m -> m.id, m -> m.name));
    }

    public String name(Long id) {
        return id == null ? null : names(Set.of(id)).get(id);
    }

    @Transactional(readOnly = true)
    public Optional<Long> idByName(String name) {
        return name == null ? Optional.empty() : repo.findByNameIgnoreCase(name.trim()).map(m -> m.id);
    }

    @Transactional
    ShippingMethodResponse add(ShippingMethodSaveRequest req) {
        requireFree(req.name(), null);
        ShippingMethod m = new ShippingMethod();
        m.name = req.name();
        save(m);
        audit.record(AuditAction.SHIPPING_METHOD_SAVED, ENTITY, m.id, "Added shipping method " + m.name, null);
        return toResponse(m);
    }

    @Transactional
    ShippingMethodResponse rename(long id, ShippingMethodSaveRequest req) {
        ShippingMethod m = find(id);
        if (req.version() == null || req.version() != m.version) {
            throw new DomainException(ErrorCode.STALE_VERSION, "This record was changed by someone else. Reload and retry.");
        }
        requireFree(req.name(), id);
        AuditChanges changes = AuditChanges.diff().field("name", m.name, req.name());
        m.name = req.name();
        save(m);
        audit.record(AuditAction.SHIPPING_METHOD_SAVED, ENTITY, id, "Saved shipping method " + m.name, changes);
        return toResponse(m);
    }

    @Transactional
    ShippingMethodResponse setArchived(long id, boolean archived) {
        ShippingMethod m = find(id);
        if ((m.archivedAt != null) != archived) {
            m.archivedAt = archived ? Instant.now() : null;
            save(m);
            audit.record(archived ? AuditAction.ARCHIVED : AuditAction.UPDATED, ENTITY, id,
                    (archived ? "Archived" : "Restored") + " shipping method " + m.name, null);
        }
        return toResponse(m);
    }

    private ShippingMethod find(long id) {
        return repo.findById(id).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND,
                "That shipping method doesn't exist."));
    }

    private void requireFree(String name, Long self) {
        repo.findByNameIgnoreCase(name).filter(m -> !m.id.equals(self)).ifPresent(m -> {
            throw exists();
        });
    }

    /** The unique index is the last word when two admins add the same name at once. */
    private void save(ShippingMethod m) {
        try {
            repo.saveAndFlush(m);
        } catch (DataIntegrityViolationException e) {
            throw exists();
        }
    }

    private static DomainException exists() {
        return new DomainException(ErrorCode.SHIPPING_METHOD_EXISTS, "That shipping method already exists.");
    }

    private static ShippingMethodResponse toResponse(ShippingMethod m) {
        return new ShippingMethodResponse(m.id, m.name, m.archivedAt != null, m.version);
    }
}
