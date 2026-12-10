package io.github.sanguin3g.gameshop.community;

import io.github.sanguin3g.gameshop.account.Account;
import io.github.sanguin3g.gameshop.order.OwnedGame;
import java.util.List;

/**
 * A public profile. {@code library} and {@code activity} are empty when the owner hides them
 * from others ({@code libraryHidden}); the owner always sees their own.
 */
public record Profile(Account account, boolean own, int gamesOwned, int reviewCount, long helpfulReceived,
                      List<OwnedGame> showcase, List<OwnedGame> library, boolean libraryHidden,
                      List<ReviewView> reviews, List<Activity> activity) { }
