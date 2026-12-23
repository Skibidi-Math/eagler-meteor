package meteorport.features.anysign;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class AnySignTest {

    @Test
    void theModuleIsNamedAsTheMods() {
        AnySign module = new AnySign();
        assertThat(module.id()).isEqualTo("anysign");
        assertThat(module.name()).isEqualTo("Any Sign");
        assertThat(module.isMeteorPort()).isTrue();
    }
}
