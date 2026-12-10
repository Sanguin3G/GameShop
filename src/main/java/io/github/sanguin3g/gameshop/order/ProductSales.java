package io.github.sanguin3g.gameshop.order;

import java.math.BigDecimal;

/** One row of the best-sellers report. */
public record ProductSales(String productName, long unitsSold, BigDecimal revenue) {
}
