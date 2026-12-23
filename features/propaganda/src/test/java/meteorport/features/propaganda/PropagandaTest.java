package meteorport.features.propaganda;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class PropagandaTest {

    @Test
    void theModsFourAdsShip() {
        assertThat(Propaganda.ADS).hasSize(4);
        assertThat(Propaganda.ADS[0]).isEqualTo("discord.gg/dupes");
        assertThat(Propaganda.ADS[1]).isEqualTo("instagram.com/fakefourloko");
        assertThat(Propaganda.ADS[2]).isEqualTo("glitcha.wtf");
        assertThat(Propaganda.ADS[3]).isEqualTo("github.com/sponsors/crosby-moe");
    }

    @Test
    void theSpawnPaceIsTheModsThirtySeconds() {
        assertThat(Propaganda.SPAWN_INTERVAL_TICKS).isEqualTo(20 * 30);
        assertThat(Propaganda.AD_LIFETIME_TICKS).isEqualTo(20 * 15);
    }

    @Test
    void spawningAddsOneAdAtATime() {
        Propaganda module = new Propaganda();
        assertThat(module.count()).isZero();
        module.spawn();
        assertThat(module.count()).isEqualTo(1);
        module.spawn();
        assertThat(module.count()).isEqualTo(2);
    }
}
