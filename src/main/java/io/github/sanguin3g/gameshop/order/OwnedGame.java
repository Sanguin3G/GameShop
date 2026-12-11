package io.github.sanguin3g.gameshop.order;

import java.time.Instant;

/** A game someone bought here, and when they first bought it. */
public record OwnedGame(Long productId, String name, String imageUrl, Instant since) { }
