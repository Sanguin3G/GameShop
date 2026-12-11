package io.github.sanguin3g.gameshop.discover;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.sanguin3g.gameshop.catalog.Category;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.discover.Pick.Reason;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** The ranking on its own: no Spring, no database. */
class DiscoverServiceTest {

    private final Category coop = category(1L, "Co-op");
    private final Category horror = category(2L, "Horror");

    private final Product deepRock = game(1L, "Deep Rock Galactic", coop, "4.9", false);
    private final Product helldivers = game(2L, "Helldivers 2", coop, "4.6", false);
    private final Product vermintide = game(3L, "Vermintide 2", coop, "4.5", false);
    private final Product residentEvil = game(4L, "Resident Evil 4", horror, "4.8", true);
    private final Product phasmophobia = game(5L, "Phasmophobia", horror, "4.4", false);
    private final List<Product> pool = List.of(deepRock, helldivers, vermintide, residentEvil, phasmophobia);

    @Test
    void gamesBoughtTogetherComeFirstAndSayWhy() {
        // Three other players own Deep Rock Galactic and Vermintide 2.
        var together = Map.of(vermintide.getId(), Map.of(deepRock.getId(), 3));

        List<Pick> picks = DiscoverService.rank(pool, Set.of(deepRock.getId()), Set.of(deepRock.getId()), together, Map.of());

        assertThat(picks.getFirst().game()).isEqualTo(vermintide);
        assertThat(picks.getFirst().reason()).isEqualTo(Reason.BOUGHT_TOGETHER);
        assertThat(picks.getFirst().because()).isEqualTo(deepRock);
        assertThat(picks.getFirst().buyers()).isEqualTo(3);
    }

    @Test
    void theSameShelfBeatsAnotherShelf() {
        List<Pick> picks = DiscoverService.rank(pool, Set.of(deepRock.getId()), Set.of(deepRock.getId()), Map.of(), Map.of());

        assertThat(picks.getFirst().game()).isEqualTo(helldivers);
        assertThat(picks.getFirst().reason()).isEqualTo(Reason.SAME_SHELF);
        assertThat(picks).extracting(Pick::game).doesNotContain(deepRock);
    }

    @Test
    void withNothingToGoOnStaffPicksAndSalesSpeak() {
        List<Pick> picks = DiscoverService.rank(pool, Set.of(), Set.of(), Map.of(), Map.of(phasmophobia.getId(), 40));

        assertThat(picks).extracting(Pick::reason).doesNotContain(Reason.BOUGHT_TOGETHER, Reason.SAME_SHELF);
        assertThat(picks.stream().filter(p -> p.game() == residentEvil).findFirst().orElseThrow().reason())
                .isEqualTo(Reason.STAFF_PICK);
    }

    @Test
    void passedGamesStayOut() {
        List<Pick> picks = DiscoverService.rank(pool, Set.of(), Set.of(helldivers.getId()), Map.of(), Map.of());

        assertThat(picks).extracting(Pick::game).doesNotContain(helldivers).hasSize(4);
    }

    private static Category category(Long id, String name) {
        Category category = new Category(name, "", id.intValue());
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private static Product game(Long id, String name, Category category, String rating, boolean staffPick) {
        Product p = new Product(name, "https://example.com/" + id + ".jpg", new BigDecimal("19.99"), "",
                category, LocalDate.of(2020, 1, 1), new BigDecimal(rating), 10, staffPick, null);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }
}
