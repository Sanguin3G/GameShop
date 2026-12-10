package io.github.sanguin3g.gameshop.community;

/** A review action that isn't allowed, with a message the person can act on. */
public class ReviewException extends RuntimeException {

    public ReviewException(String message) {
        super(message);
    }
}
