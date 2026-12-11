package io.github.sanguin3g.gameshop.order;

import java.math.BigDecimal;
import java.time.Instant;

/** One row of the admin order list, read straight from the database by a JPQL constructor query. */
public record OrderSummary(Long id, String customer, Instant createdAt, long itemCount, BigDecimal total) {
}
