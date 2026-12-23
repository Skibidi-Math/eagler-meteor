package meteorport.features.hideplayers;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class HidePlayersTest {

    @Test
    void theModsSettingsShip() {
        HidePlayers module = new HidePlayers();
        assertThat(module.hideAll()).isTrue();
        assertThat(module.distance()).isEqualTo(5f);
    }
}
