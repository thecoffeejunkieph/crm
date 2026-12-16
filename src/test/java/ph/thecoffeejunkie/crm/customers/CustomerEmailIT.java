package ph.thecoffeejunkie.crm.customers;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.ContactPrincipal;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** One active customer per email, across business emails and active contacts' emails. */
@IntegrationTest
class CustomerEmailIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private final String tag = "CE" + UUID.randomUUID().toString().substring(0, 8);

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from customer_contact where customer_id in (select id from customer where display_name like ?)", tag + "%");
        jdbc.update("delete from customer where display_name like ?", tag + "%");
        jdbc.update("delete from app_user where email like ?", tag + "%");
    }

    private long user(String name, String role, String first) {
        return jdbc.queryForObject("with u as (insert into app_user (email, first_name, last_name) "
                + "values (?, ?, 'Reyes') returning id) insert into user_role select id, ? from u returning user_id",
                Long.class, tag + name + "@ce.it", first, role);
    }

    private static RequestPostProcessor as(long id, Role role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new StaffPrincipal(id, "u" + id + "@ce.it", "A U", Set.of(role), Set.of()), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private static RequestPostProcessor asContact(long contactId, long customerId) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new ContactPrincipal(contactId, customerId, "c" + contactId + "@ce.it", "Contact"), null,
                List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))));
    }

    private String mail(String name) {
        return tag.toLowerCase() + name + "@ce.ph";
    }

    private String body(String name, String email, String phone, Long version) {
        return "{\"type\":\"BUSINESS\",\"displayName\":\"" + tag + name + "\""
                + (email == null ? "" : ",\"email\":\"" + email + "\"") + ",\"phone\":\"" + phone
                + "\",\"paymentTermId\":3" + (version == null ? "" : ",\"version\":" + version) + "}";
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b,
                               RequestPostProcessor who, String json) throws Exception {
        return mvc.perform(b.with(who).with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions create(RequestPostProcessor who, String name, String email) throws Exception {
        return send(post("/api/customers"), who, body(name, email, "111", null));
    }

    private long createdId(RequestPostProcessor who, String name, String email) throws Exception {
        return ((Number) JsonPath.read(create(who, name, email).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(), "$.id")).longValue();
    }

    private ResultActions addContact(RequestPostProcessor who, long customerId, String email) throws Exception {
        return send(post("/api/customers/" + customerId + "/contacts"), who,
                "{\"name\":\"Cee\",\"email\":\"" + email + "\",\"portalEnabled\":true}");
    }

    /** A customer inserted by SQL, as old data is: no check ran. */
    private long seeded(String name, String email, Long repId) {
        return jdbc.queryForObject("insert into customer (type, display_name, email, payment_term_id, assigned_rep_id) "
                + "values ('BUSINESS', ?, ?, 3, ?) returning id", Long.class, tag + name, email, repId);
    }

    private static ResultActions duplicate(ResultActions r, String message) throws Exception {
        return r.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[0].message").value(message));
    }

    @Test
    void emailIsRequired() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        for (String missing : new String[] {null, "", "  "}) {
            create(admin, "none", missing).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("email"));
        }
    }

    @Test
    void duplicateBusinessEmailNamesCustomerAndRep() throws Exception {
        long a = user("a", "SALES", "Sam"), b = user("b", "SALES", "Bea");
        createdId(as(a, Role.SALES), "first", mail("dup"));
        duplicate(create(as(b, Role.SALES), "second", mail("dup").toUpperCase()),
                "Already a customer: " + tag + "first, handled by Sam Reyes.");
    }

    @Test
    void duplicateOfUnassignedCustomer() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        createdId(admin, "first", mail("un"));
        duplicate(create(admin, "second", mail("un")), "Already a customer: " + tag + "first, no rep assigned.");
    }

    @Test
    void duplicateOfContactEmail() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long first = createdId(admin, "first", mail("own"));
        addContact(admin, first, mail("ct")).andExpect(status().isOk());
        duplicate(create(admin, "second", mail("ct")), "Already a customer: " + tag + "first, no rep assigned.");
    }

    @Test
    void contactEmailOfAnotherCustomerRefused() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        createdId(admin, "first", mail("biz"));
        long second = createdId(admin, "second", mail("other"));
        duplicate(addContact(admin, second, mail("biz")), "Already a customer: " + tag + "first, no rep assigned.");
    }

    @Test
    void contactMayShareOwnCustomersEmail() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long id = createdId(admin, "first", mail("own"));
        addContact(admin, id, mail("own")).andExpect(status().isOk());
    }

    @Test
    void archivedCustomersDoNotCount() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long id = createdId(admin, "first", mail("gone"));
        jdbc.update("update customer set archived_at = now() where id = ?", id);
        create(admin, "second", mail("gone")).andExpect(status().isOk());
    }

    @Test
    void archivedContactsDoNotCount() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long id = createdId(admin, "first", mail("own"));
        addContact(admin, id, mail("ct")).andExpect(status().isOk());
        jdbc.update("update customer_contact set archived_at = now() where customer_id = ?", id);
        create(admin, "second", mail("ct")).andExpect(status().isOk());
    }

    @Test
    void sharedEmailStillSavesWhenUnchanged() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        seeded("one", mail("shared"), null);
        long two = seeded("two", mail("shared"), null);
        send(put("/api/customers/" + two), admin, body("two", mail("shared"), "222", 0L)).andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("222"));
    }

    @Test
    void sharedMixedCaseEmailStillSavesWhenUnchanged() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        String mixed = mail("mixed").replace("mixed", "MiXed");
        seeded("one", mixed, null);
        long two = seeded("two", mixed, null);
        send(put("/api/customers/" + two), admin, body("two", mixed, "222", 0L)).andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("222"));
    }

    @Test
    void twoContactsOfOneCustomerCannotShareAnEmail() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long id = createdId(admin, "first", mail("own"));
        addContact(admin, id, mail("ct")).andExpect(status().isOk());
        duplicate(addContact(admin, id, mail("ct")), "A contact with this email already exists.");
    }

    @Test
    void changingToATakenEmailRefused() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        createdId(admin, "first", mail("taken"));
        long second = createdId(admin, "second", mail("mine"));
        duplicate(send(put("/api/customers/" + second), admin, body("second", mail("taken"), "111", 0L)),
                "Already a customer: " + tag + "first, no rep assigned.");
    }

    @Test
    void placeholderRefusedOnCreate() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        String placeholder = tag.toLowerCase() + "x@placeholder.invalid";
        create(admin, "ph", placeholder).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[0].message").value("Enter a real email address."));
        long id = createdId(admin, "host", mail("host"));
        addContact(admin, id, placeholder).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Enter a real email address."));
    }

    @Test
    void ownPlaceholderKeptOnEdit() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long id = seeded("ph", null, null);
        String placeholder = "customer-" + id + "@placeholder.invalid";
        jdbc.update("update customer set email = ? where id = ?", placeholder, id);
        send(put("/api/customers/" + id), admin, body("ph", placeholder, "999", 0L)).andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("999"));
    }

    @Test
    void portalContactGetsGenericMessage() throws Exception {
        long rep = user("rep", "SALES", "Sam");
        seeded("theirs", mail("biz"), rep);
        long other = seeded("others", mail("other"), rep);
        jdbc.update("insert into customer_contact (customer_id, name, email, portal_enabled) values (?, 'K', ?, true)",
                other, mail("ct"));
        long mine = seeded("mine", mail("mine"), null);
        long me = jdbc.queryForObject("insert into customer_contact (customer_id, name, email, portal_enabled) "
                + "values (?, 'Me', ?, true) returning id", Long.class, mine, mail("me"));
        for (String taken : new String[] {mail("biz"), mail("ct")}) {
            String res = send(post("/api/portal/contacts"), asContact(me, mine),
                    "{\"name\":\"N\",\"email\":\"" + taken + "\",\"portalEnabled\":false}")
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"))
                    .andExpect(jsonPath("$.errors[0].message").value("This email is already in use."))
                    .andReturn().getResponse().getContentAsString();
            assertThat(res).doesNotContain(tag + "theirs", tag + "others", "Sam");
        }
    }

    @Test
    void simultaneousCreatesLetOneThrough() throws Exception {
        long a = user("a", "SALES", "Sam"), b = user("b", "SALES", "Bea");
        var codes = race(() -> create(as(a, Role.SALES), "r1", mail("race")).andReturn().getResponse().getStatus(),
                () -> create(as(b, Role.SALES), "r2", mail("race")).andReturn().getResponse().getStatus());
        assertThat(codes).containsExactlyInAnyOrder(200, 409);
    }

    @Test
    void simultaneousCustomerAndContactLetOneThrough() throws Exception {
        var admin = as(user("adm", "ADMIN", "Ad"), Role.ADMIN);
        long host = createdId(admin, "host", mail("host"));
        var codes = race(() -> create(admin, "r1", mail("race")).andReturn().getResponse().getStatus(),
                () -> addContact(admin, host, mail("race")).andReturn().getResponse().getStatus());
        assertThat(codes).containsExactlyInAnyOrder(200, 409);
    }

    @SafeVarargs
    private static List<Integer> race(Callable<Integer>... tasks) throws Exception {
        var pool = Executors.newFixedThreadPool(tasks.length);
        var start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (var t : tasks) {
            results.add(pool.submit(() -> {
                start.await();
                return t.call();
            }));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (var f : results) {
            codes.add(f.get());
        }
        pool.shutdown();
        return codes;
    }
}
