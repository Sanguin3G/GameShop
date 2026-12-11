package io.github.sanguin3g.gameshop.community;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What the review form posts. */
public record ReviewForm(
        @NotNull(message = "Pick thumbs up or thumbs down.") Boolean recommended,
        @NotBlank(message = "Write a sentence or two about why.")
        @Size(min = 10, max = 2000, message = "Keep it between 10 and 2,000 characters.") String body) {

    public static ReviewForm empty() {
        return new ReviewForm(null, "");
    }
}
