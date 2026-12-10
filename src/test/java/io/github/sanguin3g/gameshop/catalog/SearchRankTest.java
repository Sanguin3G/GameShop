package io.github.sanguin3g.gameshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** How well a name matches what was typed in the header search. */
class SearchRankTest {

    @Test
    void aNameThatStartsWithTheTermRanksFirst() {
        assertThat(CatalogService.matchRank("Warframe", "warfra")).isZero();
        assertThat(CatalogService.matchRank("Warhammer 40,000: Darktide", "dark")).isEqualTo(1);
        assertThat(CatalogService.matchRank("Lost Judgment - The Kaito Files", "kaito")).isEqualTo(1);
        assertThat(CatalogService.matchRank("Hollow Knight", "llow")).isEqualTo(2);
    }
}
