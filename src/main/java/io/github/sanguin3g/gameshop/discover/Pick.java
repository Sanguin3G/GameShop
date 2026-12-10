package io.github.sanguin3g.gameshop.discover;

import io.github.sanguin3g.gameshop.catalog.Product;

/**
 * A game Discover suggests, and the one reason that counted most, so the page can say why.
 *
 * @param because the game the reason points at (for "players who own X"), or null
 */
public record Pick(Product game, Reason reason, Product because, int buyers) {

    public enum Reason {
        /** Players who bought a game you like also bought this one. */
        BOUGHT_TOGETHER,
        /** Same shelf (category) as a game you like. */
        SAME_SHELF,
        /** On the staff picks shelf. */
        STAFF_PICK,
        /** Sells well here, for when we know nothing about you yet. */
        BEST_SELLER
    }
}
