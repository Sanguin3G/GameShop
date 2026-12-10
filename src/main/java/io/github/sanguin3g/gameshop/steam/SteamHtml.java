package io.github.sanguin3g.gameshop.steam;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * Steam sends descriptions and system requirements as HTML. We show it on our pages, so it goes
 * through an allow-list first: text formatting, lists, https images and muted looping videos stay;
 * scripts, styles, event handlers and anything else are dropped. Without this, whoever controls
 * that HTML could run script on our site (XSS).
 */
final class SteamHtml {

    private static final Safelist ALLOWED = Safelist.basicWithImages()
            .addTags("h1", "h2", "h3", "video", "source")
            .addAttributes("video", "poster", "autoplay", "muted", "loop", "playsinline", "width", "height")
            .addAttributes("source", "src", "type")
            .addProtocols("video", "poster", "https")
            .addProtocols("source", "src", "https")
            .addProtocols("img", "src", "https");

    private SteamHtml() {
    }

    static String clean(String html) {
        if (html == null || html.isBlank()) {
            return null;
        }
        return Jsoup.clean(html, "https://store.steampowered.com/", ALLOWED);
    }

    /** Plain text, for places that should never contain markup (news snippets, language names). */
    static String text(String html) {
        return html == null ? "" : Jsoup.parse(html).text();
    }
}
