package io.github.sanguin3g.gameshop.cart;

public final class EmptyCartException extends CartException {

    public EmptyCartException() {
        super("Your cart is empty.");
    }
}
