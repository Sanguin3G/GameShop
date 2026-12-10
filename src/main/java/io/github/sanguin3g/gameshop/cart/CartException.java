package io.github.sanguin3g.gameshop.cart;

/**
 * Problems a shopper can fix themselves (empty cart, not enough stock, too many copies).
 * The class is sealed, so the compiler knows every subtype: the error handler can switch over
 * them and gets a compile error if a new kind is added without a message for it.
 */
public abstract sealed class CartException extends RuntimeException
        permits EmptyCartException, OutOfStockException, QuantityLimitException {

    protected CartException(String message) {
        super(message);
    }
}
