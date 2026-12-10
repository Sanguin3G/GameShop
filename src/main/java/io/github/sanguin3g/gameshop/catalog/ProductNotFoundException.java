package io.github.sanguin3g.gameshop.catalog;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("No game with id " + id);
    }
}
