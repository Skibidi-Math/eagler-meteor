package meteorport.features.notexturerotations;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class NoTextureRotationsTest {

    @Test
    void theModuleIsNamedAsTheMods() {
        NoTextureRotations module = new NoTextureRotations();
        assertThat(module.id()).isEqualTo("notexturerotations");
        assertThat(module.name()).isEqualTo("No Texture Rotations");
        assertThat(module.isMeteorPort()).isTrue();
    }
}
