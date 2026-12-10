package io.github.sanguin3g.gameshop.community;

import io.github.sanguin3g.gameshop.order.OwnedGame;
import java.time.Instant;
import java.util.List;

/** One line of a profile's recent activity: an order (one or more games) or a review. */
public record Activity(Instant at, Kind kind, List<OwnedGame> games) {

    public enum Kind { BOUGHT, RECOMMENDED, NOT_RECOMMENDED }
}
