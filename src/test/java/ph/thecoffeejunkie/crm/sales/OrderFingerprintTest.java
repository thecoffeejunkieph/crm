package ph.thecoffeejunkie.crm.sales;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class OrderFingerprintTest {

    private static SalesOrder order(String qty, String price) {
        SalesOrder o = new SalesOrder();
        o.customerId = 42L;
        o.paymentTermId = 3;
        o.shippingFee = new BigDecimal("0.00");
        OrderLine l = new OrderLine();
        l.productId = 7L;
        l.qty = new BigDecimal(qty);
        l.unitPrice = new BigDecimal(price);
        l.discountPct = new BigDecimal("0");
        o.lines.add(l);
        return o;
    }

    @Test
    void sameContentSameValue() {
        assertThat(OrderFingerprint.of(order("2", "112.00"))).isEqualTo(OrderFingerprint.of(order("2.000", "112")));
    }

    @Test
    void anyLineChangeDiffers() {
        long base = OrderFingerprint.of(order("2", "112.00"));
        assertThat(OrderFingerprint.of(order("3", "112.00"))).isNotEqualTo(base);
        assertThat(OrderFingerprint.of(order("2", "112.01"))).isNotEqualTo(base);
        SalesOrder discounted = order("2", "112.00");
        discounted.lines.getFirst().discountPct = new BigDecimal("5");
        assertThat(OrderFingerprint.of(discounted)).isNotEqualTo(base);
        SalesOrder terms = order("2", "112.00");
        terms.paymentTermId = 4;
        assertThat(OrderFingerprint.of(terms)).isNotEqualTo(base);
    }

    @Test
    void seededTermHashesAsTheLegacyCodeSoPendingApprovalsSurviveTheSwitch() throws Exception {
        byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                .digest("42|NET_30|0|7|2|112|0|".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        long legacy = java.nio.ByteBuffer.wrap(hash, 0, 8).getLong() & 0x000F_FFFF_FFFF_FFFFL;
        assertThat(OrderFingerprint.of(order("2", "112.00"))).isEqualTo(legacy);
    }

    @Test
    void alwaysJsSafe() {
        Random r = new Random(1);
        for (int i = 0; i < 1000; i++) {
            long v = OrderFingerprint.of(order(String.valueOf(r.nextInt(1000) + 1), r.nextInt(100000) + ".00"));
            assertThat(v).isBetween(0L, (1L << 52) - 1);
        }
    }
}
