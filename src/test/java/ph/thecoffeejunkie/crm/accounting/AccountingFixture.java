package ph.thecoffeejunkie.crm.accounting;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

/** Tagged test data for the accounting module; later tasks add helpers. */
final class AccountingFixture {

    final String tag = "AF" + UUID.randomUUID().toString().substring(0, 8);
    final JdbcTemplate jdbc;
    final MockMvc mvc;

    AccountingFixture(JdbcTemplate jdbc, MockMvc mvc) {
        this.jdbc = jdbc;
        this.mvc = mvc;
    }

    long user(String name, Role... roles) {
        long id = jdbc.queryForObject("insert into app_user (email, first_name, last_name) values (?, ?, 'U') returning id",
                Long.class, tag + name + "@af.it", name);
        for (Role r : roles) {
            jdbc.update("insert into user_role (user_id, role) values (?, ?)", id, r.name());
        }
        return id;
    }

    static RequestPostProcessor as(long userId, Role... roles) {
        Set<Role> set = Set.of(roles);
        return authentication(new UsernamePasswordAuthenticationToken(
                new StaffPrincipal(userId, "u" + userId + "@af.it", "Staff " + userId, set, Set.of()), null,
                Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r.name())).collect(Collectors.toList())));
    }

    long account(String name, String opening, LocalDate openingDate) {
        return jdbc.queryForObject("insert into cash_account (name, kind, opening_balance, opening_date) "
                + "values (?, 'BANK', ?::numeric, ?) returning id", Long.class, tag + name, opening, openingDate);
    }

    /** A tagged ledger row; a null account is Unassigned. */
    long movement(Long accountId, String date, String direction, String amount, String desc) {
        return jdbc.queryForObject("insert into cash_movement (account_id, occurred_on, direction, amount, activity, "
                + "line, source_type, source_id, description) values (?, ?::date, ?, ?::numeric, 'OPERATING', 'SALES', "
                + "'CUSTOMER_PAYMENT', ?, ?) returning id", Long.class, accountId, date, direction, amount,
                System.nanoTime(), tag + desc);
    }

    long category(String name, CategorySection section) {
        return jdbc.queryForObject("insert into expense_category (name, section) values (?, ?) returning id",
                Long.class, tag + name, section.name());
    }

    long supplier(String code) {
        return jdbc.queryForObject("insert into supplier (code, name, credit_limit) values (?, ?, 0) returning id",
                Long.class, tag + code, "Supplier " + code);
    }

    long leadSource(String name) {
        return jdbc.queryForObject("insert into lead_source (name) values (?) returning id", Long.class, tag + name);
    }

    void cleanUp() {
        String mine = "select id from cash_account where name like ?";
        jdbc.update("delete from notification where entity_type = 'EXPENSE' and entity_id in "
                + "(select id from expense where account_id in (" + mine + "))", tag + "%");
        jdbc.update("delete from cash_movement where source_type = 'EXPENSE' and source_id in "
                + "(select id from expense where account_id in (" + mine + "))", tag + "%");
        jdbc.update("delete from expense where account_id in (" + mine + ")", tag + "%");
        jdbc.update("delete from cash_movement where description like ?", tag + "%");
        jdbc.update("delete from cash_movement where account_id in (select id from cash_account where name like ?)", tag + "%");
        jdbc.update("delete from cash_transfer where from_account_id in (select id from cash_account where name like ?)", tag + "%");
        jdbc.update("delete from owner_entry where account_id in (select id from cash_account where name like ?)", tag + "%");
        jdbc.update("delete from supplier_payment where supplier_id in (select id from supplier where code like ?)", tag + "%");
        jdbc.update("delete from supplier where code like ?", tag + "%");
        jdbc.update("delete from ad_spend where source_id in (select id from lead_source where name like ?)", tag + "%");
        jdbc.update("delete from lead_source where name like ?", tag + "%");
        jdbc.update("delete from accounting_period where month between '2001-01-01' and '2001-12-01'");
        jdbc.update("delete from cash_account where name like ?", tag + "%");
        jdbc.update("delete from expense_category where name like ?", tag + "%");
        jdbc.update("delete from user_role where user_id in (select id from app_user where email like ?)", tag + "%");
        jdbc.update("delete from app_user where email like ?", tag + "%");
    }
}
