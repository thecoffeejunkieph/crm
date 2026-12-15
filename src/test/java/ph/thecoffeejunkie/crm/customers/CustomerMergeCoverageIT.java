package ph.thecoffeejunkie.crm.customers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import ph.thecoffeejunkie.crm.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/** A new table that points at customer must be handled by the merge before this passes again. */
@IntegrationTest
class CustomerMergeCoverageIT {

    @Autowired JdbcTemplate jdbc;

    @Test
    void everyForeignKeyToCustomerIsHandled() {
        assertThat(jdbc.queryForList("select k.table_name || '.' || k.column_name "
                + "from information_schema.referential_constraints r "
                + "join information_schema.key_column_usage k on k.constraint_schema = r.constraint_schema "
                + "and k.constraint_name = r.constraint_name "
                + "where r.constraint_schema = 'public' and r.unique_constraint_name = 'customer_pkey'", String.class))
                .containsExactlyInAnyOrderElementsOf(CustomerMerge.HANDLED);
    }
}
