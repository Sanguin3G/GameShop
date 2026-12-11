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

    @Test
    void newsSnippetsDropBbCodeButKeepEscapedBrackets() {
        String body = "[p][img src=\"{STEAM_CLAN_IMAGE}/44682613/7eba.jpg\"][/img][b]PATCH NOTES: \\[RC:EA:04:01][/b]"
                + "[h1]Hello Reclaimers,[/h1][p]Got a small patch ready.[/p]";
        assertThat(SteamStore.snippet(body)).isEqualTo("PATCH NOTES: [RC:EA:04:01] Hello Reclaimers, Got a small patch ready.");
    }

    @Test
    void newsUsesTheLibraryCoverElseTheFirstPicture() {
        String event = "{\"localized_title_image\":[\"t.jpg\"],\"localized_capsule_image\":[\"28e4.jpg\",null]}";
        assertThat(SteamStore.newsImage("44682613", event, ""))
                .isEqualTo("https://clan.akamai.steamstatic.com/images/44682613/28e4.jpg");
        assertThat(SteamStore.newsImage("44682613", "{}", "[img]{STEAM_CLAN_IMAGE}/44682613/b412.jpg[/img] text"))
                .isEqualTo("https://clan.akamai.steamstatic.com/images/44682613/b412.jpg");
        assertThat(SteamStore.newsImage("44682613", "{}", "no pictures")).isNull();
    }
}
