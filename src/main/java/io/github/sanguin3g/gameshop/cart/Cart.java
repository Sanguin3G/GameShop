package io.github.sanguin3g.gameshop.cart;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/**
 * The shopper's cart: product id -> quantity, kept in the HTTP session.
 * {@code @SessionScope} makes Spring create one instance per user session, so controllers can
 * inject it like any other bean instead of reading and writing session attributes by hand.
 * Only ids are stored; prices and names are always read fresh from the database.
 */
@Component
@SessionScope
public class Cart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public Map<Long, Integer> quantities() {
        return Collections.unmodifiableMap(quantities);
    }

    public int quantityOf(Long productId) {
        return quantities.getOrDefault(productId, 0);
    }

    public void set(Long productId, int quantity) {
        if (quantity <= 0) {
            quantities.remove(productId);
        } else {
            quantities.put(productId, quantity);
        }
    }

    public void remove(Long productId) {
        quantities.remove(productId);
    }

    public void clear() {
        quantities.clear();
    }

    public boolean isEmpty() {
        return quantities.isEmpty();
    }

    public int itemCount() {
        return quantities.values().stream().mapToInt(Integer::intValue).sum();
    }
}
