package io.github.sanguin3g.gameshop.order;

import java.time.Instant;

/** One game in one order, for a profile's activity list. */
public record PurchaseLine(Long orderId, Instant at, Long productId, String name, String imageUrl) { }
