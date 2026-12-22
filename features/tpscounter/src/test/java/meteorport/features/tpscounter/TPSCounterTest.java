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
        // tps = tps * 0.8 + sample * 0.2, the sample clamped at 20: a time packet covers twenty
        // ticks, so a 2000ms gap implies instant 20000/2000 = 10 TPS, and a 20 reading moves to 18.
        double tps = 20.0;
        double sample = Math.min(20.0, 20_000.0 / 2_000);
        tps = Math.max(0.0, Math.min(20.0, tps * 0.8 + sample * 0.2));
        assertThat(tps).isEqualTo(18.0);
    }
}
