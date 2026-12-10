package io.github.sanguin3g.gameshop.catalog;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * What the admin edit form sends. A record: immutable, and Spring binds the form fields
 * straight into its constructor. The annotations are checked by Bean Validation (@Valid).
 */
public record ProductForm(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 500) @Pattern(regexp = "https?://.+", message = "must be an http(s) link")
        String imageUrl,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull Long categoryId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate releaseDate, // empty: not announced yet
        @NotNull @DecimalMin("0.0") @DecimalMax("5.0") @Digits(integer = 1, fraction = 1) BigDecimal rating,
        @NotNull @Min(0) @Max(100_000) Integer stock,
        @NotBlank @Size(max = 4000) String description,
        Boolean staffPick, // an unticked checkbox sends nothing, so this can be null
        @Positive Integer steamAppId,
        Long baseGameId, // set for add-ons: the game they extend
        @Size(max = 1000) String aiContent) { // the developer's AI-generated content disclosure

    public static ProductForm empty() {
        return new ProductForm("", "", null, null, null, null, 0, "", false, null, null, null);
    }

    public boolean isStaffPickChecked() {
        return Boolean.TRUE.equals(staffPick);
    }

    public static ProductForm from(Product p) {
        return new ProductForm(p.getName(), p.getImageUrl(), p.getPrice(), p.getCategory().getId(),
                p.getReleaseDate(), p.getRating(), p.getStock(), p.getDescription(), p.isStaffPick(), p.getSteamAppId(),
                p.isAddOn() ? p.getBaseGame().getId() : null, p.getAiContent());
    }
}
