package ph.thecoffeejunkie.crm.customers;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import ph.thecoffeejunkie.crm.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/** V39 gives every customer without an email a placeholder; scratch database as in {@link LeadSourceBackfillIT}. */
@IntegrationTest
class CustomerDedupeBackfillIT {

    private static final String DB = "dedupe_backfill_t";

    @Value("${spring.datasource.url}") String url;

    private DriverManagerDataSource owner() {
        return new DriverManagerDataSource(url.replaceFirst("/crm$", "/" + DB), "crm_owner", "crm_owner");
    }

    private JdbcTemplate main() {
        return new JdbcTemplate(new DriverManagerDataSource(url, "crm_owner", "crm_owner"));
    }

    @BeforeEach
    void create() {
        drop();
        main().execute("create database " + DB);
    }

    @AfterEach
    void drop() {
        main().execute("drop database if exists " + DB + " with (force)");
    }

    private Flyway flyway(String target) {
        var c = Flyway.configure().dataSource(owner()).locations("classpath:db/migration");
        return (target == null ? c : c.target(target)).load();
    }

    @Test
    void missingEmailsBecomePlaceholders() {
        flyway("38").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(owner());
        String[] emails = {null, " ", "a@b.ph", null};
        for (int i = 0; i < emails.length; i++) {
            jdbc.update("insert into customer (type, display_name, email, archived_at) values ('INDIVIDUAL', ?, ?, "
                    + (i == 3 ? "now()" : "null") + ")", "C" + i, emails[i]);
        }

        flyway(null).migrate();

        for (int i : new int[] {0, 1, 3}) {
            assertThat(emailOf(jdbc, "C" + i)).isEqualTo("customer-" + idOf(jdbc, "C" + i) + "@placeholder.invalid");
        }
        assertThat(emailOf(jdbc, "C2")).isEqualTo("a@b.ph");
    }

    private static String emailOf(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject("select email from customer where display_name = ?", String.class, name);
    }

    private static long idOf(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject("select id from customer where display_name = ?", Long.class, name);
    }
}
