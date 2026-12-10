package io.github.sanguin3g.gameshop.steam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A game as the Steam store describes it. Price and release date can be null (unreleased games). */
public record SteamGame(int appId, String name, String imageUrl, BigDecimal price, LocalDate releaseDate,
                        String description, List<String> genres) {

    public String storeUrl() {
        return "https://store.steampowered.com/app/" + appId + "/";
    }
}
