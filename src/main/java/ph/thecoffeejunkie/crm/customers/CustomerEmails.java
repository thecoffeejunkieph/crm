package ph.thecoffeejunkie.crm.customers;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ph.thecoffeejunkie.crm.identity.Users;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * One active customer per email, counting business emails and active contacts' emails. There is no unique index
 * (existing duplicates stay until merged), so callers {@link #require} inside the saving transaction.
 */
@Component
class CustomerEmails {

    static final String PLACEHOLDER_DOMAIN = "@placeholder.invalid";
    static final String PORTAL_MESSAGE = "This email is already in use.";

    private final JdbcTemplate jdbc;
    private final Users users;

    CustomerEmails(JdbcTemplate jdbc, Users users) {
        this.jdbc = jdbc;
        this.users = users;
    }

    static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static boolean isPlaceholder(String email) {
        return email != null && normalise(email).endsWith(PLACEHOLDER_DOMAIN);
    }

    /** Why this email cannot be used for customer selfId (null = new), in staff wording; empty when free. */
    Optional<String> problem(String email, Long selfId) {
        String e = normalise(email);
        List<Object[]> rows = jdbc.query("select c.display_name, c.assigned_rep_id from customer c "
                + "where c.archived_at is null and c.id <> ? and (lower(c.email) = ? or exists (select 1 "
                + "from customer_contact k where k.customer_id = c.id and k.archived_at is null "
                + "and lower(k.email) = ?)) order by c.id limit 1",
                (rs, i) -> new Object[] {rs.getString(1), rs.getObject(2, Long.class)},
                selfId == null ? -1L : selfId, e, e);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        String name = (String) rows.get(0)[0];
        Long repId = (Long) rows.get(0)[1];
        String rep = repId == null ? null : users.displayNames(List.of(repId)).get(repId);
        return Optional.of("Already a customer: " + name + (rep == null ? ", no rep assigned." : ", handled by "
                + rep + "."));
    }

    /** Locks the email for this transaction, then throws if it cannot be used. */
    void require(String email, Long selfId, boolean portal) {
        if (isPlaceholder(email)) {
            throw error(ErrorCode.VALIDATION_FAILED, "Enter a real email address.");
        }
        // Lock first: a second saver waits here, then its lookup sees the first saver's committed row.
        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))", rs -> {
        }, normalise(email));
        problem(email, selfId).ifPresent(m -> {
            throw duplicate(portal ? PORTAL_MESSAGE : m);
        });
    }

    static DomainException duplicate(String message) {
        return error(ErrorCode.DUPLICATE, message);
    }

    private static DomainException error(ErrorCode code, String message) {
        return new DomainException(code, message,
                Map.of("errors", List.of(Map.of("field", "email", "message", message))));
    }
}
