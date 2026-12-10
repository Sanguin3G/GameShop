package io.github.sanguin3g.gameshop.cart;

import io.github.sanguin3g.gameshop.catalog.Product;
import java.math.BigDecimal;

/** One row of the cart page: the product as it is now, and how many the shopper wants. */
public record CartLine(Product product, int quantity) {

    public BigDecimal subtotal() {
        return product.getPrice().multiply(BigDecimal.valueOf(quantity));
    }

    /** True when the shopper wants more than is left (stock may have dropped since they added it). */
    public boolean exceedsStock() {
        return quantity > product.getStock();
    }
}
