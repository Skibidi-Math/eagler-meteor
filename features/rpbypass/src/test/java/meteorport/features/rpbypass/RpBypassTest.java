package meteorport.features.rpbypass;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class RpBypassTest {

    @Test
    void theModuleIsNamedAsTheMods() {
        RpBypass module = new RpBypass();
        assertThat(module.id()).isEqualTo("rpbypass");
        assertThat(module.name()).isEqualTo("Rp Bypass");
        assertThat(module.isMeteorPort()).isTrue();
    }
}
