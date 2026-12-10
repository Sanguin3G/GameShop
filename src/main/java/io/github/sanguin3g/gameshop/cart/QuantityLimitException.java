package io.github.sanguin3g.gameshop.cart;

public final class QuantityLimitException extends CartException {

    public QuantityLimitException(int limit) {
        super("You can buy at most " + limit + " copies of a game per order.");
    }
}
