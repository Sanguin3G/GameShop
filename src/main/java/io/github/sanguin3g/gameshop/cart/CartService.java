package io.github.sanguin3g.gameshop.cart;

import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CartService {

    /** Same per-game limit as the old JSP version. */
    public static final int MAX_PER_PRODUCT = 20;

    private final ProductRepository products;
    private final CatalogService catalog;

    public CartService(ProductRepository products, CatalogService catalog) {
        this.products = products;
        this.catalog = catalog;
    }

    /** Adds copies of a game, checking the per-game limit and what is in stock right now. */
    public void add(Cart cart, Long productId, int quantity) {
        setQuantity(cart, productId, cart.quantityOf(productId) + quantity);
    }

    /** Sets the quantity of a line; 0 or less removes it. */
    public void setQuantity(Cart cart, Long productId, int quantity) {
        if (quantity <= 0) {
            cart.remove(productId);
            return;
        }
        if (quantity > MAX_PER_PRODUCT) {
            throw new QuantityLimitException(MAX_PER_PRODUCT);
        }
        Product product = catalog.product(productId);
        if (quantity > product.getStock()) {
            throw new OutOfStockException(product.getName(), product.getStock());
        }
        cart.set(productId, quantity);
    }

    /**
     * Loads the products in the cart with one query and pairs them with their quantities.
     * Games that were deleted since they were added simply drop out of the cart.
     */
    public CartView view(Cart cart) {
        Map<Long, Integer> quantities = cart.quantities();
        if (quantities.isEmpty()) {
            return new CartView(List.of());
        }
        Map<Long, Product> byId = products.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        quantities.keySet().stream()
                .filter(id -> !byId.containsKey(id))
                .toList()
                .forEach(cart::remove);
        List<CartLine> lines = quantities.entrySet().stream()
                .filter(e -> byId.containsKey(e.getKey()))
                .map(e -> new CartLine(byId.get(e.getKey()), e.getValue()))
                .toList();
        return new CartView(lines);
    }
}
