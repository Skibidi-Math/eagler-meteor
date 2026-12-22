package meteorport.features.clickslot;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClickSlotTest {

    @Test
    void theSlotClampsIntoTheContainerRange() {
        assertThat(ClickSlot.clampSlot("13", "0")).isEqualTo(13);
        assertThat(ClickSlot.clampSlot("999", "0")).isEqualTo(ClickSlot.MAX_SLOT);
        assertThat(ClickSlot.clampSlot("-5", "0")).isZero();
        assertThat(ClickSlot.clampSlot("abc", "7")).isEqualTo(7);
        assertThat(ClickSlot.clampSlot(" ", "0")).isZero();
    }

    @Test
    void numbersClampAndFallBack() {
        assertThat(ClickSlot.parseInt("42", "1", 1, 10_000)).isEqualTo(42);
        assertThat(ClickSlot.parseInt("0", "50", 0, 10_000)).isZero();
        assertThat(ClickSlot.parseInt("99999", "1", 1, 10_000)).isEqualTo(10_000);
        assertThat(ClickSlot.parseInt("nope", "50", 0, 10_000)).isEqualTo(50);
        assertThat(ClickSlot.parseInt("nope", "also-nope", 0, 10_000)).isZero();
    }
}
