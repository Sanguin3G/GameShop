package io.github.sanguin3g.gameshop.steam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** The parts of SteamStore that don't need the network. */
class SteamStoreTest {

    @Test
    void readsTheAppIdFromALinkOrANumber() {
        assertThat(SteamStore.parseAppId("https://store.steampowered.com/app/548430/Deep_Rock_Galactic/")).isEqualTo(548430);
        assertThat(SteamStore.parseAppId(" 548430 ")).isEqualTo(548430);
        assertThatThrownBy(() -> SteamStore.parseAppId("deep rock")).isInstanceOf(SteamException.class);
    }

    @Test
    void namesTheLauncherBehindAPublisherAccount() {
        assertThat(SteamStore.launcher("Ubisoft Connect account (Supports Linking to Steam Account)")).isEqualTo("Ubisoft Connect");
        assertThat(SteamStore.launcher("EA Account (Supports Linking to Steam Account)")).isEqualTo("the EA app");
    }

    @Test
    void anInGameLoginIsNotALauncher() {
        assertThat(SteamStore.launcher("Embark ID (Supports Linking to Steam Account)")).isNull();
        assertThat(SteamStore.launcher("Warframe Account (Supports Linking to Steam Account)")).isNull();
        assertThat(SteamStore.launcher(null)).isNull();
    }
}
