package io.github.sanguin3g.gameshop.order;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(Long id) {
        super("No order with id " + id);
    }
}
