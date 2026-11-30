package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StreamUtils;
import ph.thecoffeejunkie.crm.IntegrationTest;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AccountingBackfillIT {

    @Autowired JdbcTemplate jdbc;

    final String tag = "AB" + UUID.randomUUID().toString().substring(0, 8);
    long paymentId, pendingId, refundId, supplierPaymentId, adSpendId;
    long maxMovementBefore;

    @BeforeEach
    void seed() {
        // V34 backfills every source in the shared DB, not just ours: cleanUp removes everything added after this.
        maxMovementBefore = jdbc.queryForObject("select coalesce(max(id), 0) from cash_movement", Long.class);
        jdbc.update("insert into warehouse (code, name, is_default) select ?, 'Fixture', true "
                + "where not exists (select 1 from warehouse where is_default and archived_at is null)", tag + "WH");
        long user = jdbc.queryForObject("insert into app_user (email, first_name, last_name) values (?, 'A', 'B') returning id",
                Long.class, tag + "@ab.it");
        long customer = jdbc.queryForObject("insert into customer (type, display_name, phone, payment_terms) "
                + "values ('BUSINESS', ?, '1', 'NET_30') returning id", Long.class, tag);
        long order = jdbc.queryForObject("insert into sales_order (number, customer_id, status, payment_terms, total, "
                + "settled_amount, created_by, ship_from_warehouse_id) values (?, ?, 'CONFIRMED', 'NET_30', 0, 0, ?, "
                + "(select id from warehouse where archived_at is null order by is_default desc, id limit 1)) returning id",
                Long.class, tag + "-SO", customer, user);
        paymentId = payment(order, user, "VERIFIED", "500.00", "10.00");
        pendingId = payment(order, user, "PENDING", "50.00", "0");
        refundId = jdbc.queryForObject("insert into refund (order_id, kind, amount, reason, status, paid_on, credit_memo_no, "
                + "requested_by) values (?, 'MONEY_ONLY', 112.00, 'test', 'PAID', '2001-06-04', ?, ?) returning id",
                Long.class, order, tag + "-CM", user);
        long supplier = jdbc.queryForObject("insert into supplier (code, name) values (?, 'S') returning id", Long.class,
                tag + "S");
        supplierPaymentId = jdbc.queryForObject("insert into supplier_payment (supplier_id, amount, paid_on) "
                + "values (?, 300.00, '2001-06-05') returning id", Long.class, supplier);
        long source = jdbc.queryForObject("insert into lead_source (name) values (?) returning id", Long.class, tag + "LS");
        adSpendId = jdbc.queryForObject("insert into ad_spend (source_id, month, amount, updated_by) "
                + "values (?, '2001-06-01', 700.00, ?) returning id", Long.class, source, user);
        jdbc.update("insert into ad_spend (source_id, month, amount, updated_by) values (?, '2001-07-01', 0, ?)", source, user);
    }

    private long payment(long order, long user, String status, String cash, String withholding) {
        return jdbc.queryForObject("insert into payment (order_id, status, method, cash_amount, withholding_amount, "
                + "received_on, submitted_by_type, submitted_by_id) values (?, ?, 'CASH', ?::numeric, ?::numeric, "
                + "'2001-06-03', 'USER', ?) returning id", Long.class, order, status, cash, withholding, user);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from cash_movement where id > ?", maxMovementBefore);
        jdbc.update("delete from ad_spend where source_id in (select id from lead_source where name like ?)", tag + "%");
        jdbc.update("delete from lead_source where name like ?", tag + "%");
        jdbc.update("delete from supplier_payment where supplier_id in (select id from supplier where code like ?)", tag + "%");
        jdbc.update("delete from supplier where code like ?", tag + "%");
        jdbc.update("delete from refund where credit_memo_no like ?", tag + "%");
        jdbc.update("delete from payment where order_id in (select id from sales_order where number like ?)", tag + "%");
        jdbc.update("delete from sales_order where number like ?", tag + "%");
        jdbc.update("delete from customer where display_name = ?", tag);
        jdbc.update("delete from warehouse where code = ?", tag + "WH");
        jdbc.update("delete from app_user where email like ?", tag + "%");
    }

    private List<String> movement(String type, long id) {
        return jdbc.query("select account_id, occurred_on, direction, amount, activity, line from cash_movement "
                + "where source_type = ? and source_id = ?", (rs, i) -> row(rs.getObject("account_id"),
                rs.getString("occurred_on"), rs.getString("direction"), rs.getString("amount"), rs.getString("activity"),
                rs.getString("line")), type, id);
    }

    private static String row(Object account, String date, String dir, String amount, String activity, String line) {
        return account + "|" + date + "|" + dir + "|" + amount + "|" + activity + "|" + line;
    }

    @Test
    void backfillPostsPastMoneyAsUnassigned() throws Exception {
        String sql = StreamUtils.copyToString(new ClassPathResource("db/migration/V34__accounting_backfill.sql").getInputStream(),
                StandardCharsets.UTF_8);
        jdbc.execute(sql);
        jdbc.execute(sql);

        assertThat(movement("CUSTOMER_PAYMENT", paymentId)).containsExactly(row(null, "2001-06-03", "IN", "500.00", "OPERATING", "CUSTOMER_RECEIPTS"));
        assertThat(movement("CUSTOMER_PAYMENT", pendingId)).isEmpty();
        assertThat(movement("REFUND", refundId)).containsExactly(row(null, "2001-06-04", "OUT", "112.00", "OPERATING", "REFUNDS"));
        assertThat(movement("SUPPLIER_PAYMENT", supplierPaymentId)).containsExactly(row(null, "2001-06-05", "OUT", "300.00", "OPERATING", "SUPPLIER_PAYMENTS"));
        assertThat(movement("AD_SPEND", adSpendId)).containsExactly(row(null, "2001-06-30", "OUT", "700.00", "OPERATING", "ADVERTISING"));
    }

    @Test
    void seedsCategoriesAndCounter() {
        var rows = jdbc.queryForList("select name || '=' || section from expense_category", String.class);
        assertThat(rows).containsExactlyInAnyOrder("Rent=OPERATING", "Salaries & wages=OPERATING", "Utilities=OPERATING",
                "Delivery & freight=OPERATING", "Fuel & transport=OPERATING", "Supplies=OPERATING", "Bank charges=OPERATING",
                "Professional fees=OPERATING", "Taxes & licenses=OPERATING", "Repairs & maintenance=OPERATING", "Other=OPERATING",
                "Freight-in=COST_OF_SALES", "Equipment=ASSET_PURCHASE", "VAT payment=TAX_REMITTANCE",
                "EWT remittance=TAX_REMITTANCE", "Income tax=TAX_REMITTANCE");
        assertThat(jdbc.queryForObject("select count(*) from document_counter where name = 'EXPENSE'", Integer.class)).isEqualTo(1);
    }
}
