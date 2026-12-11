package io.github.sanguin3g.gameshop.community;

import java.util.List;

/**
 * Reviews on a game page. {@code mine} is the viewer's own review (shown apart, with Edit),
 * {@code others} everyone else's, most helpful first.
 */
public record GameReviews(List<ReviewView> others, ReviewView mine, int count, int recommendPercent, Status status) {

    /** What the viewer can do with the review form. */
    public enum Status { GUEST, NOT_BOUGHT, CAN_WRITE, WRITTEN }
}
