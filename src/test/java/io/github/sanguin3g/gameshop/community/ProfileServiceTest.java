package io.github.sanguin3g.gameshop.community;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileServiceTest {

    @Test
    void savingKeepsTheFavouritesInTheirOrderAndAddsNewOnesAtTheEnd() {
        // The form posts ticked games in library order (58, 49, 57, 54), not in shelf order.
        assertThat(ProfileService.orderPicks(List.of(49L, 58L, 54L, 57L), List.of(58L, 49L, 57L, 54L)))
                .containsExactly(49L, 58L, 54L, 57L);
        // 58 unticked, 12 ticked.
        assertThat(ProfileService.orderPicks(List.of(49L, 58L, 54L), List.of(12L, 49L, 54L)))
                .containsExactly(49L, 54L, 12L);
    }
}
