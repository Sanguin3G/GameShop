package io.github.sanguin3g.gameshop.steam;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything a game page shows from Steam. Numbers and texts are null (lists empty) when Steam
 * doesn't report them. The HTML fields are already cleaned by {@link SteamHtml}.
 */
public record SteamDetails(
        int appId,
        // live numbers
        Integer playersNow, Long reviews, Integer metacritic, String metacriticUrl,
        String steamPrice, int steamDiscount,
        // who and where
        List<String> developers, List<String> publishers, List<String> platforms, String website,
        // what's in it
        List<String> features, String controllerSupport, Integer achievements, int dlcCount,
        String ageRating, String contentNotes, List<Language> languages,
        // media and text
        Trailer trailer, List<Screenshot> screenshots, String aboutHtml,
        String minimumHtml, String recommendedHtml,
        List<News> news) {

    public record Screenshot(String thumbnail, String full) { }

    /** hls is an HLS stream (.m3u8); the page plays it with hls.js, or natively in Safari. */
    public record Trailer(String name, String poster, String hls) { }

    public record Language(String name, boolean fullAudio) { }

    public record News(String title, String url, LocalDate date, String snippet) { }

    public String storeUrl() {
        return "https://store.steampowered.com/app/" + appId + "/";
    }

    public boolean hasRequirements() {
        return minimumHtml != null || recommendedHtml != null;
    }
}
