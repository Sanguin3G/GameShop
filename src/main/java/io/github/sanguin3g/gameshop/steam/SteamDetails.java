package io.github.sanguin3g.gameshop.steam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything a game page shows from Steam. Numbers and texts are null (lists empty) when Steam
 * doesn't report them. The HTML fields are already cleaned by {@link SteamHtml}.
 */
public record SteamDetails(
        int appId,
        // live numbers
        Integer playersNow, Long reviews, Reviews reviewScore, Integer metacritic, String metacriticUrl,
        String steamPrice, int steamDiscount,
        // who and where
        List<String> developers, List<String> publishers, List<String> platforms, String website,
        // what's in it
        List<String> features, List<String> tags, String controllerSupport, Integer achievements, int dlcCount, DlcTotal dlcTotal,
        String ageRating, String contentNotes,
        // what else you need: an outside account, a launcher, DRM
        String accountNotice, String launcher, String drmNotice,
        List<Language> languages,
        // media and text
        List<Trailer> trailers, List<Screenshot> screenshots, String aboutHtml,
        String minimumHtml, String recommendedHtml,
        List<News> news) {

    public record Screenshot(String thumbnail, String full) { }

    /** hls is an HLS stream (.m3u8); the page plays it with hls.js, or natively in Safari. */
    public record Trailer(String name, String poster, String hls) { }

    public record Language(String name, boolean fullAudio) { }

    /**
     * What every paid add-on on Steam costs together, at full price and today (the SteamDB
     * browser extension shows the same sum on store pages). Null when Steam doesn't say.
     */
    public record DlcTotal(int priced, BigDecimal regular, BigDecimal today) {
        public boolean onSale() {
            return today.compareTo(regular) < 0;
        }
    }

    /** image is the post's cover from Steam, or null. */
    public record News(String title, String url, LocalDate date, String snippet, String image) { }

    /**
     * Steam's review summary: score runs from 1 (Overwhelmingly Negative) to 9 (Overwhelmingly
     * Positive), label is its name, percent the share of positive reviews.
     */
    public record Reviews(String label, int score, int percent, long count) {
        public String tone() {
            return score >= 6 ? "positive" : score == 5 ? "mixed" : "negative";
        }
    }

    /** Trailers first, then screenshots: everything the gallery can show. */
    public int mediaCount() {
        return trailers.size() + screenshots.size();
    }

    public String storeUrl() {
        return "https://store.steampowered.com/app/" + appId + "/";
    }

    public boolean hasCatches() {
        return accountNotice != null || drmNotice != null;
    }

    public boolean hasRequirements() {
        return minimumHtml != null || recommendedHtml != null;
    }
}
