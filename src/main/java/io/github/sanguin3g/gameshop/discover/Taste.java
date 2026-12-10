package io.github.sanguin3g.gameshop.discover;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/**
 * What a shopper told Discover during this visit: games they're into and games they passed on,
 * and how far into the current crate they are. Kept in the session like the cart, so guests can
 * use Discover without an account.
 */
@Component
@SessionScope
public class Taste implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Set<Long> liked = new LinkedHashSet<>();
    private final Set<Long> passed = new LinkedHashSet<>();
    private int dug;

    /** "Into it": the game shapes the next picks. */
    public void like(Long productId) {
        passed.remove(productId);
        liked.add(productId);
    }

    /** "Pass": the game won't come up again this visit. */
    public void pass(Long productId) {
        liked.remove(productId);
        passed.add(productId);
    }

    public void forget(Long productId) {
        liked.remove(productId);
    }

    /** One more game looked at in the current crate. */
    public void dig() {
        dug++;
    }

    /** A new crate: the count starts again, but passed games stay out so the crate is fresh. */
    public void newCrate() {
        dug = 0;
    }

    public Set<Long> liked() {
        return Collections.unmodifiableSet(liked);
    }

    public Set<Long> passed() {
        return Collections.unmodifiableSet(passed);
    }

    public int dug() {
        return dug;
    }
}
