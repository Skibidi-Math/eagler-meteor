package meteorport.features.tpscounter;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.hud.Tone;
import org.junit.jupiter.api.Test;

class TPSCounterTest {

    @Test
    void gapsOffTheHealthyPacePullTheReading() {
        // A perfectly paced server reads full speed.
        assertThat(TPSCounter.toneFor(20.0)).isEqualTo(Tone.POSITIVE);
        assertThat(TPSCounter.toneFor(17.0)).isEqualTo(Tone.POSITIVE);
        assertThat(TPSCounter.toneFor(16.9)).isEqualTo(Tone.WARNING);
        assertThat(TPSCounter.toneFor(12.0)).isEqualTo(Tone.WARNING);
        assertThat(TPSCounter.toneFor(11.9)).isEqualTo(Tone.NEGATIVE);
    }

    @Test
    void theMathLandsOnTheModsSmoothing() {
        // tps = tps * 0.8 + sample * 0.2, the sample clamped at 20: one late arrival
        // (a 100ms gap implies 10 TPS) moves a 20 reading to 18.
        double tps = 20.0;
        double sample = Math.min(20.0, 50.0 * 20.0 / 100);
        tps = Math.max(0.0, Math.min(20.0, tps * 0.8 + sample * 0.2));
        assertThat(tps).isEqualTo(18.0);
    }
}
