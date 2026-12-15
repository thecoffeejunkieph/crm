package ph.thecoffeejunkie.crm.customers;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;
import ph.thecoffeejunkie.crm.shared.StaffPrincipal;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

/** Customer CSV import reports email problems per row; export leaves placeholder addresses blank. */
@IntegrationTest
class CustomerSheetsIT {

    private static final String HEADER = "type,displayName,email,paymentTerms\n";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private final String tag = "CS" + UUID.randomUUID().toString().substring(0, 8);
    private RequestPostProcessor admin;

    @BeforeEach
    void seed() {
        long id = jdbc.queryForObject("with u as (insert into app_user (email, first_name, last_name) "
                + "values (?, 'Ad', 'Min') returning id) insert into user_role select id, 'ADMIN' from u "
                + "returning user_id", Long.class, tag + "adm@cs.it");
        admin = authentication(new UsernamePasswordAuthenticationToken(
                new StaffPrincipal(id, "adm@cs.it", "Admin", Set.of(Role.ADMIN), Set.of()), null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from customer where display_name like ?", tag + "%");
        jdbc.update("delete from app_user where email like ?", tag + "%");
    }

    private String mail(String name) {
        return tag.toLowerCase() + name + "@cs.ph";
    }

    private long seeded(String name, String email) {
        return jdbc.queryForObject("insert into customer (type, display_name, email, payment_term_id) "
                + "values ('BUSINESS', ?, ?, 3) returning id", Long.class, tag + name, email);
    }

    private ResultActions importFile(String csv, boolean dryRun) throws Exception {
        return mvc.perform(multipart("/api/customers/import").file(new MockMultipartFile("file", "c.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8))).param("dryRun", String.valueOf(dryRun)).with(csrf(mvc))
                .with(admin));
    }

    private int created() {
        return jdbc.queryForObject("select count(*) from customer where display_name like ?", Integer.class,
                tag + "imp%");
    }

    private String row(String name, String email) {
        return "BUSINESS," + tag + name + "," + (email == null ? "" : email) + ",Net 30\n";
    }

    @Test
    void blankEmailIsARowError() throws Exception {
        for (boolean dryRun : new boolean[] {true, false}) {
            importFile(HEADER + row("imp1", null), dryRun).andExpect(status().isOk())
                    .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.errors[0].row").value(2))
                    .andExpect(jsonPath("$.errors[0].message", startsWith("email")));
            assertThat(created()).isZero();
        }
    }

    @Test
    void takenEmailIsARowError() throws Exception {
        seeded("first", mail("taken"));
        for (boolean dryRun : new boolean[] {true, false}) {
            importFile(HEADER + row("imp1", mail("taken").toUpperCase()), dryRun).andExpect(status().isOk())
                    .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.errors.length()").value(1))
                    .andExpect(jsonPath("$.errors[0].row").value(2)).andExpect(jsonPath("$.errors[0].message")
                            .value("Already a customer: " + tag + "first, no rep assigned."));
            assertThat(created()).isZero();
        }
    }

    @Test
    void emailRepeatedInFileIsARowError() throws Exception {
        String csv = HEADER + row("imp1", "A@" + tag + ".ph") + row("imp2", "a@" + tag + ".ph");
        for (boolean dryRun : new boolean[] {true, false}) {
            importFile(csv, dryRun).andExpect(status().isOk()).andExpect(jsonPath("$.created").value(0))
                    .andExpect(jsonPath("$.errors.length()").value(1)).andExpect(jsonPath("$.errors[0].row").value(3))
                    .andExpect(jsonPath("$.errors[0].message").value("This email is repeated in the file."));
            assertThat(created()).isZero();
        }
    }

    @Test
    void exportLeavesPlaceholdersBlank() throws Exception {
        seeded("imp1", "customer-1@placeholder.invalid");
        String csv = mvc.perform(get("/api/customers/export").with(admin)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains(tag + "imp1").doesNotContain("placeholder.invalid");
    }

    @Test
    void exportedPlaceholderRowReimportsAsRowError() throws Exception {
        seeded("imp1", "customer-1@placeholder.invalid");
        String[] lines = mvc.perform(get("/api/customers/export").with(admin)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8).split("\r?\n");
        String mine = java.util.Arrays.stream(lines).filter(l -> l.contains(tag + "imp1")).findFirst().orElseThrow();
        for (boolean dryRun : new boolean[] {true, false}) {
            importFile(lines[0] + "\n" + mine + "\n", dryRun).andExpect(status().isOk())
                    .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.errors[0].row").value(2))
                    .andExpect(jsonPath("$.errors[0].message", startsWith("email")));
        }
    }
}
