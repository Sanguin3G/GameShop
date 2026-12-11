package io.github.sanguin3g.gameshop.cart;

public final class OutOfStockException extends CartException {

    private final String productName;
    private final int available;

    public OutOfStockException(String productName, int available) {
        super(available == 0
                ? productName + " is sold out."
                : "Only " + available + " left of " + productName + ".");
        this.productName = productName;
        this.available = available;
    }

    public String getProductName() {
        return productName;
    }

    public int getAvailable() {
        return available;
    }
}
