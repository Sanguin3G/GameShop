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
        Integer playersNow, Long reviews, Integer metacritic, String metacriticUrl,
        String steamPrice, int steamDiscount,
        // who and where
        List<String> developers, List<String> publishers, List<String> platforms, String website,
        // what's in it
        List<String> features, String controllerSupport, Integer achievements, int dlcCount, DlcTotal dlcTotal,
        String ageRating, String contentNotes,
        // what else you need: an outside account, a launcher, DRM
        String accountNotice, String launcher, String drmNotice,
        List<Language> languages,
        // media and text
        Trailer trailer, List<Screenshot> screenshots, String aboutHtml,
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

    public record News(String title, String url, LocalDate date, String snippet) { }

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
