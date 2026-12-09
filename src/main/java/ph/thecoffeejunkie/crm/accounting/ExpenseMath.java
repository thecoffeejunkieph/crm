package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Net, input VAT, EWT and cash paid from a gross amount; every step rounds HALF_UP to 2 dp. */
final class ExpenseMath {

    private static final BigDecimal VAT_DIVISOR = new BigDecimal("1.12");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    record Amounts(BigDecimal net, BigDecimal inputVat, BigDecimal ewt, BigDecimal cashPaid) {
    }

    private ExpenseMath() {
    }

    static Amounts compute(BigDecimal gross, VatTreatment t, BigDecimal ewtPct) {
        gross = gross.setScale(2, RoundingMode.HALF_UP);
        BigDecimal net = t == VatTreatment.VATABLE ? gross.divide(VAT_DIVISOR, 2, RoundingMode.HALF_UP) : gross;
        BigDecimal pct = ewtPct == null ? BigDecimal.ZERO : ewtPct;
        BigDecimal ewt = net.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return new Amounts(net, gross.subtract(net), ewt, gross.subtract(ewt));
    }
}
