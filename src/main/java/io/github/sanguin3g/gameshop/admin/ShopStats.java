package io.github.sanguin3g.gameshop.admin;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The numbers at the top of the admin dashboard: the last 30 days, compared with the 30 before. */
public record ShopStats(BigDecimal revenue, BigDecimal previousRevenue,
                        long orders, long previousOrders,
                        long customers, long lowStock, long soldOut) {

    public Integer revenueChange() {
        return percentChange(revenue, previousRevenue);
    }

    public Integer ordersChange() {
        return percentChange(BigDecimal.valueOf(orders), BigDecimal.valueOf(previousOrders));
    }

    /** Whole-percent change, or null when there is nothing to compare with. */
    static Integer percentChange(BigDecimal now, BigDecimal before) {
        if (before.signum() == 0) {
            return null;
        }
        return now.subtract(before).multiply(BigDecimal.valueOf(100))
                .divide(before, 0, RoundingMode.HALF_UP).intValue();
    }
}
