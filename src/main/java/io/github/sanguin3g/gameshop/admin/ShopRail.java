package io.github.sanguin3g.gameshop.admin;

import java.math.BigDecimal;

/**
 * The facts in the admin's right-hand rail, shown on every admin page: what the shop runs on,
 * how the shelves look, and how today is going.
 */
public record ShopRail(String java, String springBoot, String database,
                       long games, long plenty, long lowStock, long soldOut, long onSteam,
                       long ordersToday, BigDecimal revenueToday, long ordersThisWeek) {

    /** Share of the catalog, in whole percent, for the stock bar and its rows. */
    public long percent(long part) {
        return games == 0 ? 0 : Math.round(part * 100.0 / games);
    }
}
