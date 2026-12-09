package ph.thecoffeejunkie.crm.accounting;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static ph.thecoffeejunkie.crm.accounting.VatTreatment.EXEMPT;
import static ph.thecoffeejunkie.crm.accounting.VatTreatment.NON_VAT;
import static ph.thecoffeejunkie.crm.accounting.VatTreatment.VATABLE;

class ExpenseMathTest {

    private static ExpenseMath.Amounts compute(String gross, VatTreatment t, String pct) {
        return ExpenseMath.compute(new BigDecimal(gross), t, pct == null ? null : new BigDecimal(pct));
    }

    private static void assertAmounts(ExpenseMath.Amounts a, String net, String vat, String ewt, String cash) {
        assertThat(a.net()).isEqualByComparingTo(net);
        assertThat(a.inputVat()).isEqualByComparingTo(vat);
        assertThat(a.ewt()).isEqualByComparingTo(ewt);
        assertThat(a.cashPaid()).isEqualByComparingTo(cash);
    }

    @Test
    void vatableWithEwt() {
        assertAmounts(compute("1120.00", VATABLE, "2"), "1000.00", "120.00", "20.00", "1100.00");
    }

    @Test
    void smallVatableWithEwtRoundsEachStep() {
        assertAmounts(compute("100.00", VATABLE, "2"), "89.29", "10.71", "1.79", "98.21");
    }

    @Test
    void nonVatTakesNoVatOut() {
        assertAmounts(compute("500.00", NON_VAT, "1"), "500.00", "0.00", "5.00", "495.00");
    }

    @Test
    void exemptWithoutEwtPaysGross() {
        assertAmounts(compute("250.00", EXEMPT, null), "250.00", "0.00", "0.00", "250.00");
    }
}
