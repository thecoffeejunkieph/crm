package ph.thecoffeejunkie.crm.purchasing;

import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import ph.thecoffeejunkie.crm.inventory.InventoryFixture;

import java.math.BigDecimal;

/**
 * Wraps {@link InventoryFixture} (users, warehouses, products, stock) and adds suppliers. Takes the application
 * context instead of StockLedger, which is package-private to inventory.
 */
final class PurchasingFixture {

    final InventoryFixture inv;
    private final JdbcTemplate jdbc;

    PurchasingFixture(JdbcTemplate jdbc, TransactionTemplate tx, ApplicationContext ctx) {
        this.jdbc = jdbc;
        this.inv = InventoryFixture.create(jdbc, tx, ctx);
    }

    String code(String suffix) {
        return inv.tag + suffix;
    }

    long supplier(String code, BigDecimal limit) {
        return jdbc.queryForObject("insert into supplier (code, name, credit_limit) values (?, ?, ?) returning id",
                Long.class, inv.tag + code, "Supplier " + code, limit);
    }

    private Long accountId;

    /** One cash account for the fixture's supplier payments; removed with its movements in {@link #cleanUp()}. */
    long account() {
        if (accountId == null) {
            accountId = jdbc.queryForObject("insert into cash_account (name, kind, opening_balance, opening_date) "
                    + "values (?, 'BANK', 0, '2000-01-01') returning id", Long.class, inv.tag + "ACC");
        }
        return accountId;
    }

    void cleanUp() {
        jdbc.update("delete from cash_movement where account_id in (select id from cash_account where name like ?)", inv.tag + "%");
        jdbc.update("delete from cash_account where name like ?", inv.tag + "%");
        jdbc.update("update product set preferred_supplier_id = null where sku like ?", inv.tag + "%");
        jdbc.update("delete from stock_receipt where purchase_order_id in (select id from purchase_order where supplier_id in "
                + "(select id from supplier where code like ?))", inv.tag + "%");
        jdbc.update("delete from supplier_payment where supplier_id in (select id from supplier where code like ?)", inv.tag + "%");
        jdbc.update("delete from purchase_order where supplier_id in (select id from supplier where code like ?)", inv.tag + "%");
        jdbc.update("delete from supplier where code like ?", inv.tag + "%");
        inv.cleanUp();
    }
}
