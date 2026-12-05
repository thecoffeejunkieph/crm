package ph.thecoffeejunkie.crm.settings;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class SettingsListsIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    final String tag = "SL" + UUID.randomUUID().toString().substring(0, 6);
    long admin;
    long rep;
    long wh;

    @BeforeEach
    void seed() {
        admin = user("adm", Role.ADMIN);
        rep = user("rep", Role.SALES);
        wh = user("wh", Role.WAREHOUSE);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from payment_term where id > 4");
        jdbc.update("delete from shipping_method where id > 6");
        jdbc.update("delete from app_user where email like ?", tag + "%");
    }

    private long user(String name, Role role) {
        return jdbc.queryForObject("with u as (insert into app_user (email, first_name, last_name) values (?, ?, 'U') returning id) insert into user_role select id, ? from u "
                + "returning user_id", Long.class, tag + name + "@sl.it", name, role.name());
    }

    private static RequestPostProcessor as(long id, Role role) {
        return authentication(new UsernamePasswordAuthenticationToken(new StaffPrincipal(id, "u" + id + "@sl.it",
                "Staff " + id, Set.of(role), Set.of()), null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.with(csrf(mvc)).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions send(MockHttpServletRequestBuilder b, String body, long user, Role role) throws Exception {
        return mvc.perform(json(b, body).with(as(user, role)));
    }

    private long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void seededTermsAndMethods() throws Exception {
        mvc.perform(get("/api/payment-terms").with(as(rep, Role.SALES))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1)).andExpect(jsonPath("$[0].name").value("Due on Receipt"))
                .andExpect(jsonPath("$[0].days").value(0))
                .andExpect(jsonPath("$[1].name").value("Net 15")).andExpect(jsonPath("$[1].days").value(15))
                .andExpect(jsonPath("$[2].name").value("Net 30")).andExpect(jsonPath("$[2].days").value(30))
                .andExpect(jsonPath("$[3].id").value(4)).andExpect(jsonPath("$[3].name").value("Net 60"))
                .andExpect(jsonPath("$[3].days").value(60));
        mvc.perform(get("/api/shipping-methods").with(as(wh, Role.WAREHOUSE))).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Lalamove", "CAPEX", "AP Cargo", "Moreta Shipping Lines",
                        "Drop&Go", "Self Pickup")));
    }

    @Test
    void adminAddsRenamesArchivesRestoresTerm() throws Exception {
        long id = id(send(post("/api/payment-terms"), "{\"name\":\"Net 45\",\"days\":45}", admin, Role.ADMIN)
                .andExpect(status().isCreated()));
        send(put("/api/payment-terms/" + id), "{\"name\":\"Net 50\",\"days\":50,\"version\":0}", admin, Role.ADMIN)
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Net 50"))
                .andExpect(jsonPath("$.days").value(50));
        mvc.perform(post("/api/payment-terms/" + id + "/archive").with(csrf(mvc)).with(as(admin, Role.ADMIN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));
        mvc.perform(get("/api/payment-terms").with(as(admin, Role.ADMIN)))
                .andExpect(jsonPath("$[*].name", not(hasItem("Net 50"))));
        mvc.perform(get("/api/payment-terms?includeArchived=true").with(as(rep, Role.SALES)))
                .andExpect(jsonPath("$[*].name", not(hasItem("Net 50"))));
        mvc.perform(get("/api/payment-terms?includeArchived=true").with(as(admin, Role.ADMIN)))
                .andExpect(jsonPath("$[*].name", hasItem("Net 50")));
        mvc.perform(post("/api/payment-terms/" + id + "/restore").with(csrf(mvc)).with(as(admin, Role.ADMIN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(false));
        mvc.perform(get("/api/payment-terms").with(as(admin, Role.ADMIN)))
                .andExpect(jsonPath("$[*].name", hasItem("Net 50")));
    }

    @Test
    void duplicateNameIs409() throws Exception {
        send(post("/api/payment-terms"), "{\"name\":\" net 30 \",\"days\":30}", admin, Role.ADMIN)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYMENT_TERM_EXISTS"));
        send(post("/api/shipping-methods"), "{\"name\":\"lalamove\"}", admin, Role.ADMIN)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SHIPPING_METHOD_EXISTS"));
    }

    @Test
    void shippingMethodAddRenameArchive() throws Exception {
        long id = id(send(post("/api/shipping-methods"), "{\"name\":\"Pigeon\"}", admin, Role.ADMIN)
                .andExpect(status().isCreated()));
        send(put("/api/shipping-methods/" + id), "{\"name\":\"Eagle\",\"version\":0}", admin, Role.ADMIN)
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Eagle"));
        mvc.perform(post("/api/shipping-methods/" + id + "/archive").with(csrf(mvc)).with(as(admin, Role.ADMIN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));
        mvc.perform(get("/api/shipping-methods").with(as(admin, Role.ADMIN)))
                .andExpect(jsonPath("$[*].name", not(hasItem("Eagle"))));
    }

    @Test
    void nonAdminCannotWrite() throws Exception {
        send(post("/api/payment-terms"), "{\"name\":\"Net 90\",\"days\":90}", rep, Role.SALES)
                .andExpect(status().isForbidden());
        send(post("/api/shipping-methods"), "{\"name\":\"Pigeon\"}", rep, Role.SALES)
                .andExpect(status().isForbidden());
    }

    @Test
    void daysOutOfRangeIs400() throws Exception {
        send(post("/api/payment-terms"), "{\"name\":\"Bad\",\"days\":-1}", admin, Role.ADMIN)
                .andExpect(status().isBadRequest());
        send(post("/api/payment-terms"), "{\"name\":\"Bad\",\"days\":366}", admin, Role.ADMIN)
                .andExpect(status().isBadRequest());
    }

    @Test
    void staleVersionIs409() throws Exception {
        long id = id(send(post("/api/payment-terms"), "{\"name\":\"Net 45\",\"days\":45}", admin, Role.ADMIN));
        send(put("/api/payment-terms/" + id), "{\"name\":\"Net 46\",\"days\":46,\"version\":5}", admin, Role.ADMIN)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }
}
