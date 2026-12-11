package io.github.sanguin3g.gameshop.web;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Formatting helpers for templates, called as ${@fmt.money(price)}. Prices are always shown in USD. */
@Component("fmt")
public class Formats {

    private final Clock clock;

    public Formats(Clock clock) {
        this.clock = clock;
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.US).withZone(ZoneId.systemDefault());

    public String money(BigDecimal amount) {
        // NumberFormat is not thread-safe, so make a new one per call.
        if (amount == null) {
            return "";
        }
        return amount.signum() == 0 ? "Free" : NumberFormat.getCurrencyInstance(Locale.US).format(amount);
    }

    public String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    public String dateTime(Instant instant) {
        return instant == null ? "" : DATE_TIME.format(instant);
    }

    /** "March 2026", for "member since". */
    public String month(Instant instant) {
        return instant == null ? "" : MONTH.format(instant.atZone(clock.getZone()));
    }

    /** "just now", "5 minutes ago", "3 days ago"; older than a month shows the date. */
    public String ago(Instant instant) {
        Duration age = Duration.between(instant, clock.instant());
        if (age.toMinutes() < 1) {
            return "just now";
        }
        if (age.toHours() < 1) {
            return plural(age.toMinutes(), "minute") + " ago";
        }
        if (age.toDays() < 1) {
            return plural(age.toHours(), "hour") + " ago";
        }
        if (age.toDays() < 30) {
            return plural(age.toDays(), "day") + " ago";
        }
        return DATE.format(instant.atZone(clock.getZone()));
    }

    /** "Good morning" / "Good afternoon" / "Good evening" for the admin dashboard. */
    public String greeting() {
        int hour = clock.instant().atZone(clock.getZone()).getHour();
        return hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
    }

    /** e.g. "Thursday, December 10" */
    public String today() {
        return DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US).format(clock.instant().atZone(clock.getZone()));
    }

    /** The name to greet someone by: "admin" for admin@gamestore.com, "maya" for maya.chen. */
    public String firstName(String username) {
        String name = username == null ? "" : username.split("[@._]")[0];
        return name.isEmpty() ? "there" : name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    }

    /** The letter on someone's monogram. */
    public String initial(String username) {
        return username == null || username.isBlank() ? "?" : username.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    /** One of five monogram colours, always the same for the same person. */
    public int tone(String username) {
        return username == null ? 0 : Math.floorMod(username.toLowerCase(Locale.ROOT).hashCode(), 5);
    }

    private static String plural(long n, String unit) {
        return n + " " + unit + (n == 1 ? "" : "s");
    }
}
