package meteorport.features.warnunsafe;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class WarnUnsafeTest {

    @Test
    void theModsOwnUnsafeListIsWhatThePortChecks() {
        // The mod's list: VanillaFly, InvDrop, NoFall - the port's ids for them.
        assertThat(WarnUnsafe.UNSAFE_IDS)
                .containsExactly("vanillafly", "dropall", "no-fall");
    }
}
