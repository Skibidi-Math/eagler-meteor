package meteorport.features.macrogui;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class MacroGuiTest {

    @Test
    void theMacrosOwnCommandNeverRecords() {
        assertThat(MacroGui.isOwnCommand(".macrogui finish")).isTrue();
        assertThat(MacroGui.isOwnCommand(".MacroGUI record x")).isTrue();
        assertThat(MacroGui.isOwnCommand("hello")).isFalse();
        assertThat(MacroGui.isOwnCommand(".click 13 1")).isFalse();
        assertThat(MacroGui.isOwnCommand(null)).isFalse();
    }

    @Test
    void aRecordedCommandKeepsItsPrefix() {
        MacroGui.ChatStep step = new MacroGui.ChatStep(5, ".click 13 1");
        assertThat(step.message).startsWith(".");
        assertThat(step.delay).isEqualTo(5);
    }
}
