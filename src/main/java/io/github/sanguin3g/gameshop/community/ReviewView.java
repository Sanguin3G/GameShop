package io.github.sanguin3g.gameshop.community;

import java.time.Instant;

/**
 * A review as a page shows it: who wrote it (and how many games they bought here), the game,
 * the verdict, and how many people found it helpful.
 */
public record ReviewView(Long id, String author, long authorGames, Long productId, String productName,
                         String productImage, boolean recommended, String body, Instant createdAt,
                         boolean edited, long helpful, boolean helpfulToViewer, boolean mine) { }
