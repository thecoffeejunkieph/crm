package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.MailIntegrationTest;
import ph.thecoffeejunkie.crm.MailSupport;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.util.Set;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@MailIntegrationTest
class AccountingSecurityIT {

    static final String PW = "correct-horse-battery";
    static final String USERS = "(select id from app_user where email like '%@acctsec.it')";
    static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JavaMailSender sender;

    @BeforeEach
    void setUp() {
        clean();
        MailSupport.stub(sender);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from one_time_token where created_by in " + USERS
                + " or (subject_type = 'USER' and subject_id in " + USERS + ")");
        jdbc.update("update app_setting set updated_by = null where updated_by in " + USERS);
        jdbc.update("delete from user_role where user_id in " + USERS);
        jdbc.update("delete from app_user where email like '%@acctsec.it'");
    }

    record Person(long id, String email, Role role) { }

    private Person user(String email, Role role) {
        long id = jdbc.queryForObject("insert into app_user (email, password_hash, first_name, last_name) "
                + "values (?, ?, 'Ana', 'Books') returning id", Long.class, email, BCRYPT.encode(PW));
        jdbc.update("insert into user_role (user_id, role) values (?, ?)", id, role.name());
        return new Person(id, email, role);
    }

    private static RequestPostProcessor as(Person u) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new StaffPrincipal(u.id, u.email, "Ana Books", Set.of(u.role), Set.of()), null,
                java.util.List.of(new SimpleGrantedAuthority("ROLE_" + u.role))));
    }

    private ResultActions invite(Person admin, String email, String roles) throws Exception {
        return mvc.perform(post("/api/admin/users").with(as(admin)).with(csrf(mvc))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"firstName\":\"New\",\"lastName\":\"Person\",\"roles\":["
                        + roles + "],\"warehouseIds\":[]}"));
    }

    @Test
    void accountantMustEnrol2fa() throws Exception {
        user("acct@acctsec.it", Role.ACCOUNTANT);
        mvc.perform(post("/api/auth/login").with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"acct@acctsec.it\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.next").value("ENROL_TOTP"));
    }

    @Test
    void accountantCannotCombineWithSalesOrWarehouse() throws Exception {
        Person admin = user("admin@acctsec.it", Role.ADMIN);
        invite(admin, "as@acctsec.it", "\"ACCOUNTANT\",\"SALES\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED")).andExpect(jsonPath("$.field").value("roles"));
        invite(admin, "aw@acctsec.it", "\"ACCOUNTANT\",\"WAREHOUSE\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("roles"));
        invite(admin, "aa@acctsec.it", "\"ACCOUNTANT\",\"ADMIN\"").andExpect(status().isCreated());
    }

    @Test
    void accountantCannotReachSalesOrPurchasing() throws Exception {
        Person acct = user("reach@acctsec.it", Role.ACCOUNTANT);
        for (String url : new String[]{"/api/orders", "/api/suppliers", "/api/purchase-orders",
                "/api/inventory/overview", "/api/transfers"}) {
            mvc.perform(get(url).with(as(acct))).andExpect(status().isForbidden());
        }
        // ...but the shared endpoints are open to the accountant.
        mvc.perform(get("/api/me").with(as(acct))).andExpect(status().isOk());
        mvc.perform(get("/api/notifications/unread-count").with(as(acct))).andExpect(status().isOk());
    }

    @Test
    void accountantCannotDisable2fa() throws Exception {
        Person acct = user("off@acctsec.it", Role.ACCOUNTANT);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/me/totp")
                        .with(as(acct)).with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
