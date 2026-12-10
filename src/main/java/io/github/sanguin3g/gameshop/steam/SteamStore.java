package io.github.sanguin3g.gameshop.steam;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;

/**
 * Reads game details from Steam's public store and stats endpoints (no API key needed).
 * Admins use it to add or refresh a game; game pages use it to show live Steam info.
 * Answers are kept for a while, so a busy game page doesn't send a request to Steam per visitor.
 */
@Component
public class SteamStore {

    private static final Pattern STORE_LINK = Pattern.compile("/app/(\\d{1,9})");
    private static final Pattern BARE_ID = Pattern.compile("\\d{1,9}");
    private static final DateTimeFormatter STEAM_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US);
    private static final Duration DETAILS_TTL = Duration.ofMinutes(30);
    private static final Duration PLAYERS_TTL = Duration.ofMinutes(5);
    private static final int MAX_DLC_PRICED = 250; // keeps the request URL a sensible length
    /** Steam lists 20+ "categories" per game; these are the ones a buyer cares about. */
    private static final Set<String> FEATURES = Set.of("Single-player", "Online Co-op", "Co-op", "Multi-player",
            "Online PvP", "PvP", "Shared/Split Screen", "Cross-Platform Multiplayer", "Full controller support",
            "Steam Workshop", "In-App Purchases");

    private final RestClient store;
    private final RestClient api;
    private final Clock clock;
    private final Map<Integer, Cached<Data>> details = new ConcurrentHashMap<>();
    private final Map<Integer, Cached<Integer>> players = new ConcurrentHashMap<>();
    private final Map<Integer, Cached<List<SteamDetails.News>>> news = new ConcurrentHashMap<>();
    private final Map<Integer, Cached<SteamDetails.DlcTotal>> dlcTotals = new ConcurrentHashMap<>();

    public SteamStore(Clock clock) {
        this.clock = clock;
        // Short timeouts: a person is waiting on the page, and Steam is sometimes slow.
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(3));
        requests.setReadTimeout(Duration.ofSeconds(6));
        this.store = RestClient.builder().baseUrl("https://store.steampowered.com/api").requestFactory(requests).build();
        this.api = RestClient.builder().baseUrl("https://api.steampowered.com").requestFactory(requests).build();
    }

    /** Accepts "548430" or a store link like https://store.steampowered.com/app/548430/Deep_Rock_Galactic/. */
    public static int parseAppId(String input) {
        String text = input == null ? "" : input.strip();
        Matcher link = STORE_LINK.matcher(text);
        if (link.find()) {
            return Integer.parseInt(link.group(1));
        }
        if (BARE_ID.matcher(text).matches()) {
            return Integer.parseInt(text);
        }
        throw new SteamException("Paste a Steam store link or the number from it, like 548430.");
    }

    /** What an admin needs to add the game to the shop. Always asks Steam (an admin wants it fresh). */
    public SteamGame fetch(int appId) {
        details.remove(appId);
        return toGame(appId, data(appId));
    }

    /** Everything a game page shows from Steam: live numbers, studio, features, media, requirements, news. */
    public SteamDetails details(int appId) {
        Data d = data(appId);
        List<String> features = d.categories() == null ? List.of()
                : d.categories().stream().map(Category::description).filter(FEATURES::contains).toList();
        List<SteamDetails.Screenshot> shots = d.screenshots() == null ? List.of()
                : d.screenshots().stream().limit(6)
                        .map(s -> new SteamDetails.Screenshot(s.thumbnail(), s.full())).toList();
        List<String> platforms = new ArrayList<>();
        if (d.platforms() != null) {
            if (d.platforms().windows()) platforms.add("Windows");
            if (d.platforms().mac()) platforms.add("macOS");
            if (d.platforms().linux()) platforms.add("Linux / Steam Deck");
        }
        SteamDetails.Trailer trailer = d.movies() == null ? null : d.movies().stream()
                .filter(m -> m.hls() != null)
                .findFirst()
                .map(m -> new SteamDetails.Trailer(m.name(), m.thumbnail(), m.hls()))
                .orElse(null);
        boolean onSale = d.price() != null && d.price().discountPercent() > 0;
        return new SteamDetails(appId,
                playersNow(appId),
                d.recommendations() == null ? null : d.recommendations().total(),
                d.metacritic() == null ? null : d.metacritic().score(),
                d.metacritic() == null ? null : d.metacritic().url(),
                d.free() ? "Free to play" : d.price() == null ? null : d.price().finalFormatted(),
                onSale ? d.price().discountPercent() : 0,
                orEmpty(d.developers()), orEmpty(d.publishers()), platforms, blankToNull(d.website()),
                features, controllerSupport(d.controllerSupport()),
                d.achievements() == null ? null : d.achievements().total(),
                d.dlc() == null ? 0 : d.dlc().size(), dlcTotal(appId, d.dlc()),
                ageRating(d.ratings()),
                d.contentDescriptors() == null ? null : blankToNull(d.contentDescriptors().notes()),
                blankToNull(d.accountNotice()), launcher(d.accountNotice()), blankToNull(d.drmNotice()),
                languages(d.supportedLanguages()),
                trailer, shots, SteamHtml.clean(d.aboutTheGame()),
                SteamHtml.clean(requirement(d.pcRequirements(), "minimum")),
                SteamHtml.clean(requirement(d.pcRequirements(), "recommended")),
                news(appId));
    }

    /** The developers' own latest announcements on Steam (patch notes, seasons, events). */
    public List<SteamDetails.News> news(int appId) {
        return cached(news, appId, DETAILS_TTL, () -> {
            try {
                NewsEnvelope body = api.get()
                        .uri("/ISteamNews/GetNewsForApp/v2/?appid={id}&count=3&maxlength=400"
                                + "&feeds=steam_community_announcements&format=json", appId)
                        .retrieve().body(NewsEnvelope.class);
                if (body == null || body.appnews() == null || body.appnews().newsitems() == null) {
                    return List.of();
                }
                return body.appnews().newsitems().stream()
                        .map(n -> new SteamDetails.News(n.title(), n.url(),
                                LocalDate.ofInstant(Instant.ofEpochSecond(n.date()), ZoneOffset.UTC),
                                snippet(n.contents())))
                        .toList();
            } catch (RestClientException e) {
                return List.of();
            }
        });
    }

    /**
     * Adds up the prices of a game's add-ons with one request: Steam's appdetails takes many ids
     * at once when it is only asked for prices. Free add-ons come back without a price and are skipped.
     */
    private SteamDetails.DlcTotal dlcTotal(int appId, List<Long> dlc) {
        if (dlc == null || dlc.isEmpty()) {
            return null;
        }
        return cached(dlcTotals, appId, DETAILS_TTL, () -> {
            String ids = dlc.stream().limit(MAX_DLC_PRICED).map(String::valueOf).collect(Collectors.joining(","));
            try {
                Map<String, JsonNode> body = store.get()
                        .uri("/appdetails?appids={ids}&cc=us&filters=price_overview", ids)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() { });
                if (body == null) {
                    return null;
                }
                long regular = 0, today = 0;
                int priced = 0;
                for (JsonNode entry : body.values()) {
                    JsonNode price = entry.path("data").path("price_overview");
                    if (price.isObject()) {
                        regular += price.path("initial").asLong(0);
                        today += price.path("final").asLong(0);
                        priced++;
                    }
                }
                return priced == 0 ? null : new SteamDetails.DlcTotal(priced,
                        BigDecimal.valueOf(regular, 2), BigDecimal.valueOf(today, 2));
            } catch (RestClientException e) {
                return null; // nice to have, not worth failing the page for
            }
        });
    }

    /** People in the game on Steam right now, or null if Steam doesn't say. */
    public Integer playersNow(int appId) {
        return cached(players, appId, PLAYERS_TTL, () -> {
            try {
                PlayersEnvelope body = api.get()
                        .uri("/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid={id}", appId)
                        .retrieve().body(PlayersEnvelope.class);
                return body == null || body.response() == null || body.response().result() != 1
                        ? null : body.response().playerCount();
            } catch (RestClientException e) {
                return null; // a missing player count is not worth failing the page for
            }
        });
    }

    private Data data(int appId) {
        return cached(details, appId, DETAILS_TTL, () -> {
            Map<String, Envelope> body;
            try {
                body = store.get()
                        .uri("/appdetails?appids={id}&cc=us&l=en", appId)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() { });
            } catch (RestClientException e) {
                throw new SteamException("Couldn't reach the Steam store. Try again in a moment.");
            }
            Envelope envelope = body == null ? null : body.get(String.valueOf(appId));
            if (envelope == null || !envelope.success() || envelope.data() == null) {
                throw new SteamException("Steam has no game with id " + appId + ".");
            }
            return envelope.data();
        });
    }

    private <T> T cached(Map<Integer, Cached<T>> cache, int appId, Duration ttl, Supplier<T> load) {
        Instant now = clock.instant();
        Cached<T> hit = cache.get(appId);
        if (hit != null && hit.until().isAfter(now)) {
            return hit.value();
        }
        T value = load.get();
        cache.put(appId, new Cached<>(value, now.plus(ttl)));
        return value;
    }

    private static SteamGame toGame(int appId, Data d) {
        BigDecimal price = d.free() ? BigDecimal.ZERO
                : d.price() == null ? null
                : BigDecimal.valueOf(d.price().initial(), 2); // the regular price, not a sale price
        String image = d.headerImage() == null ? "" : d.headerImage().replaceFirst("\\?.*$", "");
        List<String> genres = d.genres() == null ? List.of() : d.genres().stream().map(Genre::description).toList();
        // Steam sends the base game's id as a string ("fullgame": {"appid": "292030", ...}).
        boolean addOn = "dlc".equals(d.type()) && d.fullgame() != null && d.fullgame().appid() != null;
        return new SteamGame(appId, d.name(), image, price, releaseDate(d.releaseDate()),
                HtmlUtils.htmlUnescape(d.shortDescription() == null ? "" : d.shortDescription()), genres,
                addOn ? Integer.valueOf(d.fullgame().appid()) : null, addOn ? d.fullgame().name() : null);
    }

    private static LocalDate releaseDate(Release release) {
        if (release == null || release.comingSoon() || release.date() == null) {
            return null;
        }
        try {
            return LocalDate.parse(release.date(), STEAM_DATE);
        } catch (DateTimeParseException e) {
            return null; // e.g. "Q3 2027": leave it for the admin to fill in
        }
    }

    /** News posts use BBCode and image placeholders; keep only the first sentences of plain text. */
    private static String snippet(String contents) {
        String text = SteamHtml.text(contents == null ? ""
                : contents.replaceAll("\\[[^\\]]*\\]", " ").replaceAll("\\{STEAM_CLAN_IMAGE}\\S*", " "));
        text = text.replaceAll("\\s+", " ").strip();
        return text.length() <= 220 ? text : text.substring(0, text.lastIndexOf(' ', 220)) + "...";
    }

    /** "English<strong>*</strong>, French, ...<br><strong>*</strong>languages with full audio support" */
    private static List<SteamDetails.Language> languages(String html) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        String list = html.split("(?i)<br")[0];
        return java.util.Arrays.stream(list.split(","))
                .map(part -> new SteamDetails.Language(SteamHtml.text(part).replace("*", "").strip(), part.contains("*")))
                .filter(l -> !l.name().isEmpty())
                .toList();
    }

    /** pc_requirements is an object with "minimum" and "recommended", or an empty list when there are none. */
    private static String requirement(Object requirements, String key) {
        return requirements instanceof Map<?, ?> map && map.get(key) instanceof String html ? html : null;
    }

    /** Steam's ratings map has an entry per rating board; PEGI and ESRB are the familiar ones. */
    private static String ageRating(Object ratings) {
        if (!(ratings instanceof Map<?, ?> boards)) {
            return null;
        }
        for (String board : List.of("pegi", "esrb")) {
            if (boards.get(board) instanceof Map<?, ?> r && r.get("rating") instanceof String value && !value.isBlank()) {
                return board.toUpperCase(Locale.ROOT) + " " + value.toUpperCase(Locale.ROOT);
            }
        }
        return null;
    }

    /**
     * Steam lists the outside account a game needs, but not the launcher. These publishers' accounts
     * always come with their own launcher, so we can name it; others (Embark ID, Warframe Account)
     * are just a login inside the game.
     */
    private static final Map<String, String> LAUNCHERS = Map.of(
            "ubisoft", "Ubisoft Connect",
            "ea account", "the EA app",
            "rockstar", "the Rockstar Games Launcher",
            "battle.net", "Battle.net",
            "epic", "the Epic Games launcher",
            "2k account", "the 2K launcher");

    static String launcher(String accountNotice) {
        if (accountNotice == null) {
            return null;
        }
        String notice = accountNotice.toLowerCase(Locale.ROOT);
        return LAUNCHERS.entrySet().stream()
                .filter(entry -> notice.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }

    private static String controllerSupport(String value) {
        return value == null ? null : switch (value) {
            case "full" -> "Full controller support";
            case "partial" -> "Partial controller support";
            default -> null;
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static List<String> orEmpty(List<String> list) {
        return list == null ? List.of() : list;
    }

    private record Cached<T>(T value, Instant until) { }

    // The parts of Steam's JSON this shop uses. Unknown fields are ignored.
    record Envelope(boolean success, Data data) { }

    record Data(String name,
                String type, // "game" or "dlc"
                FullGame fullgame, // for DLC: the base game
                @JsonProperty("is_free") boolean free,
                @JsonProperty("short_description") String shortDescription,
                @JsonProperty("header_image") String headerImage,
                @JsonProperty("release_date") Release releaseDate,
                @JsonProperty("price_overview") Price price,
                List<Genre> genres,
                List<Category> categories,
                List<String> developers,
                List<String> publishers,
                List<Screenshot> screenshots,
                Metacritic metacritic,
                Platforms platforms,
                Recommendations recommendations,
                @JsonProperty("about_the_game") String aboutTheGame,
                @JsonProperty("pc_requirements") Object pcRequirements, // an object, or [] when empty
                @JsonProperty("supported_languages") String supportedLanguages,
                @JsonProperty("controller_support") String controllerSupport,
                @JsonProperty("content_descriptors") ContentDescriptors contentDescriptors,
                Achievements achievements,
                List<Long> dlc,
                Object ratings,
                List<Movie> movies,
                String website,
                @JsonProperty("ext_user_account_notice") String accountNotice, // e.g. "EA Account (Supports Linking to Steam Account)"
                @JsonProperty("drm_notice") String drmNotice) { } // e.g. "Denuvo Anti-tamper"

    record FullGame(String appid, String name) { }

    record Release(@JsonProperty("coming_soon") boolean comingSoon, String date) { }

    record Price(String currency, long initial,
                 @JsonProperty("discount_percent") int discountPercent,
                 @JsonProperty("final_formatted") String finalFormatted) { }

    record Genre(String description) { }

    record Category(String description) { }

    record Screenshot(@JsonProperty("path_thumbnail") String thumbnail, @JsonProperty("path_full") String full) { }

    record Metacritic(int score, String url) { }

    record Platforms(boolean windows, boolean mac, boolean linux) { }

    record Recommendations(long total) { }

    record Achievements(Integer total) { }

    record ContentDescriptors(String notes) { }

    record Movie(String name, String thumbnail, @JsonProperty("hls_h264") String hls) { }

    record NewsEnvelope(AppNews appnews) { }

    record AppNews(List<NewsItem> newsitems) { }

    record NewsItem(String title, String url, long date, String contents) { }

    record PlayersEnvelope(Players response) { }

    record Players(@JsonProperty("player_count") Integer playerCount, int result) { }
}
