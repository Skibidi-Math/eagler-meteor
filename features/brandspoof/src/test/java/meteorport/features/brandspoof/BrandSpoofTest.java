package meteorport.features.brandspoof;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class BrandSpoofTest {

    @Test
    void theModuleIsNamedAsTheMods() {
        BrandSpoof module = new BrandSpoof();
        assertThat(module.id()).isEqualTo("brandspoof");
        assertThat(module.name()).isEqualTo("Brand Spoof");
        assertThat(module.isMeteorPort()).isTrue();
    }
}
