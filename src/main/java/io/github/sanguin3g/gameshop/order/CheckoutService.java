package io.github.sanguin3g.gameshop.order;

import io.github.sanguin3g.gameshop.account.Account;
import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.EmptyCartException;
import io.github.sanguin3g.gameshop.cart.OutOfStockException;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutService {

    private final ProductRepository products;
    private final AccountRepository accounts;
    private final OrderRepository orders;

    public CheckoutService(ProductRepository products, AccountRepository accounts, OrderRepository orders) {
        this.products = products;
        this.accounts = accounts;
        this.orders = orders;
    }

    /**
     * Turns the cart into an order, all or nothing.
     * <p>
     * Everything runs in one database transaction. Stock is taken game by game with a conditional
     * UPDATE; if any game runs short, an exception is thrown and Spring rolls the whole transaction
     * back, so stock already taken for the other games is put back and no order is saved.
     * <p>
     * The caller clears the cart only after this method returns, i.e. after the commit.
     */
    @Transactional
    public Order checkout(String username, Cart cart) {
        if (cart.isEmpty()) {
            throw new EmptyCartException();
        }
        // Take stock in product-id order: two checkouts that share games then lock the rows in
        // the same order and can't deadlock each other.
        Map<Long, Integer> wanted = new TreeMap<>(cart.quantities());

        wanted.forEach((productId, quantity) -> {
            if (products.takeStock(productId, quantity) == 0) {
                Product product = products.findById(productId)
                        .orElseThrow(() -> new OutOfStockException("A game in your cart", 0));
                throw new OutOfStockException(product.getName(), product.getStock());
            }
        });

        // takeStock() cleared the persistence context, so load fresh copies for the order lines.
        Map<Long, Product> byId = products.findAllById(wanted.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Account account = accounts.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));

        Order order = new Order(account);
        wanted.forEach((productId, quantity) -> order.addItem(byId.get(productId), quantity));
        return orders.save(order);
    }
}
