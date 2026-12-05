package ph.thecoffeejunkie.crm.sales;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.thecoffeejunkie.crm.catalog.Catalog;
import ph.thecoffeejunkie.crm.catalog.ProductInfo;
import ph.thecoffeejunkie.crm.shared.Scope;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Java mirror of InsightsQueries.LINE_NET: each line's share of the order's ex-VAT, shipping-free goods. */
@Service
class OrderProfits {

    private static final BigDecimal VAT_DIVISOR = new BigDecimal("1.12");

    private final OrderAccess access;
    private final Catalog catalog;

    OrderProfits(OrderAccess access, Catalog catalog) {
        this.access = access;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    OrderProfit of(Scope s, long orderId) {
        SalesOrder o = access.findVisible(orderId, s);
        boolean estimate = o.status == OrderStatus.DRAFT || o.status == OrderStatus.QUOTED;
        Map<Long, ProductInfo> catalogInfo = estimate
                ? catalog.info(o.lines.stream().map(l -> l.productId).filter(Objects::nonNull).toList()) : Map.of();

        BigDecimal shippingNet = o.vat.signum() > 0
                ? o.shippingFee.divide(VAT_DIVISOR, 2, RoundingMode.HALF_UP) : o.shippingFee;
        BigDecimal netGoods = o.vatableSales.add(o.vatExemptSales).add(o.zeroRatedSales).subtract(shippingNet);
        BigDecimal gross = o.total.subtract(o.shippingFee);

        BigDecimal sales = BigDecimal.ZERO, costedSales = BigDecimal.ZERO, cost = BigDecimal.ZERO;
        int uncosted = 0;
        for (OrderLine l : o.lines) {
            BigDecimal net = gross.signum() == 0 ? BigDecimal.ZERO
                    : (l.netTotal != null ? l.netTotal : l.lineTotal).multiply(netGoods)
                            .divide(gross, MathContext.DECIMAL64);
            sales = sales.add(net);
            BigDecimal unit = estimate
                    ? (l.productId == null || catalogInfo.get(l.productId) == null ? null : catalogInfo.get(l.productId).cost())
                    : l.unitCost;
            if (unit == null) {
                uncosted++;
            } else {
                costedSales = costedSales.add(net);
                cost = cost.add(unit.multiply(l.qty));
            }
        }
        BigDecimal profit = costedSales.subtract(cost);
        BigDecimal margin = costedSales.signum() == 0 ? null
                : profit.multiply(BigDecimal.valueOf(100)).divide(costedSales, 2, RoundingMode.HALF_UP);
        return new OrderProfit(money(sales), money(cost), money(profit), margin, uncosted, estimate);
    }

    private static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
