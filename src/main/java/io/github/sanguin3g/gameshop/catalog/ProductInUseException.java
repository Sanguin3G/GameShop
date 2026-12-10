package io.github.sanguin3g.gameshop.catalog;

public class ProductInUseException extends RuntimeException {

    public ProductInUseException(String productName) {
        super(productName + " appears in past orders, so it can't be deleted. Set its stock to 0 to stop selling it.");
    }
}
