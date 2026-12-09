package ph.thecoffeejunkie.crm.customers;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ph.thecoffeejunkie.crm.shared.Like;
import ph.thecoffeejunkie.crm.shared.Scope;

/** The only place that decides which customers a staff member can see. */
final class CustomerScopes {

    private CustomerScopes() {
    }

    static Specification<Customer> visibleTo(Scope s) {
        return visibleTo(s, false);
    }

    static Specification<Customer> visibleTo(Scope s, boolean includeArchived) {
        Specification<Customer> notArchived = (r, q, cb) -> includeArchived ? null : cb.isNull(r.get("archivedAt"));
        return switch (s.role()) {
            case ADMIN -> notArchived;
            case SALES -> notArchived.and((r, q, cb) -> cb.equal(r.get("assignedRepId"), s.userId()));
            case WAREHOUSE, ACCOUNTANT -> (r, q, cb) -> cb.disjunction();
        };
    }

    static Specification<Customer> idEquals(long id) {
        return (r, q, cb) -> cb.equal(r.get("id"), id);
    }

    static Specification<Customer> active() {
        return (r, q, cb) -> cb.isNull(r.get("archivedAt"));
    }

    /** Case-insensitive contains over name, business name, email, phone, social, or an active contact's details. */
    static Specification<Customer> matches(String q) {
        if (q == null || q.isBlank()) {
            return Specification.unrestricted();
        }
        String like = Like.contains(q);
        return (r, cq, cb) -> cb.or(
                cb.like(cb.lower(r.get("displayName")), like, '\\'),
                cb.like(cb.lower(cb.coalesce(r.<String>get("businessName"), "")), like, '\\'),
                cb.like(cb.lower(cb.coalesce(r.<String>get("email"), "")), like, '\\'),
                cb.like(cb.lower(cb.coalesce(r.<String>get("phone"), "")), like, '\\'),
                cb.like(cb.lower(cb.coalesce(r.<String>get("socialMedia"), "")), like, '\\'),
                hasContactMatching(like).toPredicate(r, cq, cb));
    }

    /** An active contact of the customer whose name, email or phone matches the escaped {@code like} pattern. */
    static Specification<Customer> hasContactMatching(String like) {
        return (r, cq, cb) -> {
            Subquery<Long> sq = cq.subquery(Long.class);
            Root<CustomerContact> c = sq.from(CustomerContact.class);
            return cb.exists(sq.select(c.get("id")).where(
                    cb.equal(c.get("customerId"), r.get("id")),
                    cb.isNull(c.get("archivedAt")),
                    cb.or(cb.like(cb.lower(c.get("name")), like, '\\'),
                            cb.like(cb.lower(c.get("email")), like, '\\'),
                            cb.like(cb.lower(cb.coalesce(c.<String>get("phone"), "")), like, '\\'))));
        };
    }
}
