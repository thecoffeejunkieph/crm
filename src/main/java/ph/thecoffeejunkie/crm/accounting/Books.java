package ph.thecoffeejunkie.crm.accounting;

import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.Scope;

/** Who may see and change the books: ADMIN and ACCOUNTANT. */
final class Books {

    private Books() {
    }

    static boolean isBooks(Scope s) {
        return s.has(Role.ADMIN) || s.has(Role.ACCOUNTANT);
    }

    static void requireBooks(Scope s) {
        if (!isBooks(s)) {
            throw new DomainException(ErrorCode.FORBIDDEN, "Not allowed");
        }
    }
}
