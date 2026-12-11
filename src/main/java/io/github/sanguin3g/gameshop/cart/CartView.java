package io.github.sanguin3g.gameshop.cart;

import java.math.BigDecimal;
import java.util.List;

/** Everything the cart page needs, computed once by {@link CartService#view(Cart)}. */
public record CartView(List<CartLine> lines) {

    public BigDecimal total() {
        return lines.stream().map(CartLine::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int itemCount() {
        return lines.stream().mapToInt(CartLine::quantity).sum();
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public boolean hasStockProblem() {
        return lines.stream().anyMatch(CartLine::exceedsStock);
    }
}
