package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@IntegrationTest
class CashPostingIT {

    private static final AtomicLong SOURCE = new AtomicLong(System.nanoTime() % 1_000_000_000L * 1000);

    @Autowired CashPosting posting;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    AccountingFixture f;
    long account;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        account = f.account("Cash", "0", LocalDate.of(2001, 1, 1));
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from accounting_period where month = ?",
                java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Manila")).withDayOfMonth(1)));
        f.cleanUp();
    }

    private Posting posting(Long acct, LocalDate on, Direction d, String amount, long source) {
        return new Posting(acct, on, "receivedOn", d, new BigDecimal(amount), Activity.OPERATING,
                CashLine.CUSTOMER_RECEIPTS, SourceType.CUSTOMER_PAYMENT, source, "test");
    }

    private long post(Posting p) {
        return tx.execute(s -> posting.post(p));
    }

    private DomainException refused(Posting p) {
        return assertThrows(DomainException.class, () -> post(p));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> firstError(DomainException e) {
        return ((List<Map<String, String>>) e.properties().get("errors")).get(0);
    }

    private int rows(long source) {
        return jdbc.queryForObject("select count(*) from cash_movement where source_id = ?", Integer.class, source);
    }

    @Test
    void postsAMovement() {
        long src = SOURCE.incrementAndGet();
        long id = post(posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "500.00", src));
        Map<String, Object> row = jdbc.queryForMap("select * from cash_movement where id = ?", id);
        assertEquals(account, ((Number) row.get("account_id")).longValue());
        assertEquals(LocalDate.of(2001, 2, 3), ((java.sql.Date) row.get("occurred_on")).toLocalDate());
        assertEquals("IN", row.get("direction"));
        assertEquals(0, new BigDecimal("500.00").compareTo((BigDecimal) row.get("amount")));
        assertEquals("OPERATING", row.get("activity"));
        assertEquals("CUSTOMER_RECEIPTS", row.get("line"));
        assertEquals(1, rows(src));
    }

    @Test
    void postingTheSameSourceTwiceIsRefused() {
        long src = SOURCE.incrementAndGet();
        Posting p = posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "500.00", src);
        post(p);
        assertEquals(ErrorCode.INVALID_STATE, refused(p).code());
        assertEquals(1, rows(src));
    }

    @Test
    void missingOrArchivedAccountIsRefused() {
        long src = SOURCE.incrementAndGet();
        assertEquals("accountId", firstError(refused(posting(null, LocalDate.of(2001, 2, 3), Direction.IN, "1", src))).get("field"));
        assertEquals("accountId", firstError(refused(posting(-1L, LocalDate.of(2001, 2, 3), Direction.IN, "1", src))).get("field"));
        jdbc.update("update cash_account set archived_at = now() where id = ?", account);
        assertEquals("accountId", firstError(refused(posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "1", src))).get("field"));
        assertEquals(0, rows(src));
    }

    @Test
    void beforeOpeningDateIsRefused() {
        long src = SOURCE.incrementAndGet();
        assertEquals("receivedOn", firstError(refused(posting(account, LocalDate.of(2000, 12, 31), Direction.IN, "1", src))).get("field"));
    }

    @Test
    void closedMonthIsRefused() {
        jdbc.update("insert into accounting_period (month, closed_at) values ('2001-03-01', now())");
        DomainException e = refused(posting(account, LocalDate.of(2001, 3, 10), Direction.IN, "1", SOURCE.incrementAndGet()));
        assertEquals("receivedOn", firstError(e).get("field"));
        assertEquals("March 2001 is closed.", firstError(e).get("message"));
    }

    @Test
    void reverseWritesOppositeRowDatedToday() {
        long src = SOURCE.incrementAndGet();
        Posting out = new Posting(account, LocalDate.of(2001, 2, 3), "paidOn", Direction.OUT, new BigDecimal("300.00"),
                Activity.OPERATING, CashLine.REFUNDS, SourceType.REFUND, src, "refund");
        long original = post(out);

        assertEquals(Integer.valueOf(1), tx.execute(s -> posting.reverse(SourceType.REFUND, src)));

        Map<String, Object> rev = jdbc.queryForMap("select * from cash_movement where reverses_id = ?", original);
        assertEquals("IN", rev.get("direction"));
        assertEquals(0, new BigDecimal("300.00").compareTo((BigDecimal) rev.get("amount")));
        assertEquals(LocalDate.now(ZoneId.of("Asia/Manila")), ((java.sql.Date) rev.get("occurred_on")).toLocalDate());
        assertEquals(((Number) rev.get("id")).longValue(),
                jdbc.queryForObject("select reversed_by from cash_movement where id = ?", Long.class, original));
        assertNotNull(post(out));
        assertEquals(3, rows(src));
    }

    @Test
    void reverseWithNothingLiveIsANoop() {
        assertEquals(Integer.valueOf(0), tx.execute(s -> posting.reverse(SourceType.REFUND, SOURCE.incrementAndGet())));
    }

    @Test
    void reverseIsRefusedWhenTodaysMonthIsClosed() {
        long src = SOURCE.incrementAndGet();
        post(posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "500.00", src));
        jdbc.update("insert into accounting_period (month, closed_at) values (?, now())",
                java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Manila")).withDayOfMonth(1)));
        DomainException e = assertThrows(DomainException.class, () -> tx.execute(s -> posting.reverse(SourceType.CUSTOMER_PAYMENT, src)));
        assertEquals("date", firstError(e).get("field"));
        assertEquals(1, rows(src));
    }

    @Test
    void outAndInForTheSameSourceAreBothAllowed() {
        long src = SOURCE.incrementAndGet();
        post(posting(account, LocalDate.of(2001, 2, 3), Direction.OUT, "5.00", src));
        post(posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "5.00", src));
        assertEquals(2, rows(src));
    }

    @Test
    void postingOutsideATransactionIsRefused() {
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
                () -> posting.post(posting(account, LocalDate.of(2001, 2, 3), Direction.IN, "1", SOURCE.incrementAndGet())));
    }
}
