package io.github.sanguin3g.gameshop.community;

import jakarta.validation.constraints.Size;
import java.util.List;

/** The profile editor: a short bio, up to four favourite games, and who sees the rest. */
public record ProfileForm(
        @Size(max = 280, message = "Keep the bio under 280 characters.") String bio,
        boolean showLibrary,
        @Size(max = 4, message = "Pick up to four games.") List<Long> showcase) {

    public List<Long> showcaseOrEmpty() {
        return showcase == null ? List.of() : showcase;
    }
}
