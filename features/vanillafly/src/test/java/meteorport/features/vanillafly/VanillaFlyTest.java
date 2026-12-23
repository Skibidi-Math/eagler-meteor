package meteorport.features.vanillafly;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class VanillaFlyTest {

    @Test
    void theModsSpeedRangeShips() {
        VanillaFly module = new VanillaFly();
        assertThat(module.speedSetting().get()).isEqualTo(1f);
    }

    @Test
    void theModuleIsNamedAsTheMods() {
        VanillaFly module = new VanillaFly();
        assertThat(module.id()).isEqualTo("vanillafly");
        assertThat(module.name()).isEqualTo("Vanilla Fly");
    }
}
