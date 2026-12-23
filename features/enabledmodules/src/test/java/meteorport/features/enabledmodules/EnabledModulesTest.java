package meteorport.features.enabledmodules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class EnabledModulesTest {

    @Test
    void theModuleIsTheModsHud() {
        EnabledModules module = new EnabledModules();
        assertThat(module.id()).isEqualTo("enabled-modules");
        assertThat(module.name()).isEqualTo("HUD");
        assertThat(module.isMeteorPort()).isTrue();
    }
}
