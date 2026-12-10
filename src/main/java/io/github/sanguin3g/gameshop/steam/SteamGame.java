package io.github.sanguin3g.gameshop.steam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A game or add-on as the Steam store describes it. Price and release date can be null (unreleased).
 * For add-ons (DLC), baseAppId and baseName name the game it extends.
 */
public record SteamGame(int appId, String name, String imageUrl, BigDecimal price, LocalDate releaseDate,
                        String description, List<String> genres, Integer baseAppId, String baseName) {

    public boolean isAddOn() {
        return baseAppId != null;
    }

    public String storeUrl() {
        return "https://store.steampowered.com/app/" + appId + "/";
    }
}
