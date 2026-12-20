package incari.features.shiftdrag;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.event.SlotSweep;
import incari.framework.testing.TestGame;
import org.junit.jupiter.api.Test;

class ShiftDragTest {

    private final ShiftDrag module = new ShiftDrag();
    private final TestGame game = new TestGame(module);

    private boolean pressMoves(boolean shift, boolean carrying, int slot) {
        return game.slotSweep(true, shift, carrying, slot, true).quickMoveAsked();
    }

    private boolean dragMoves(int slot, boolean hasItem) {
        return game.slotSweep(false, true, false, slot, hasItem).quickMoveAsked();
    }

    @Test
    void movesEachSlotSweptOnceAsItIsEntered() {
        module.setEnabled(true);
        // The game moves the pressed slot; the module never moves it again.
        assertThat(pressMoves(true, false, 3)).isFalse();
        assertThat(dragMoves(3, true)).isFalse();
        assertThat(dragMoves(4, true)).isTrue();
        assertThat(dragMoves(4, true)).isFalse();
        assertThat(dragMoves(5, true)).isTrue();
        // Between slots, then back into the last one: nothing new entered.
        assertThat(dragMoves(SlotSweep.NO_SLOT, false)).isFalse();
        assertThat(dragMoves(5, true)).isFalse();
        assertThat(dragMoves(6, true)).isTrue();
    }

    @Test
    void skipsEmptySlots() {
        module.setEnabled(true);
        pressMoves(true, false, 0);
        assertThat(dragMoves(1, false)).isFalse();
        assertThat(dragMoves(2, true)).isTrue();
    }

    @Test
    void leavesTheGamesDragsAlone() {
        module.setEnabled(true);
        // No Shift at the press: the game's one-per-slot drag.
        pressMoves(false, false, 0);
        assertThat(dragMoves(1, true)).isFalse();
        // Items on the pointer: the game spreads them.
        pressMoves(true, true, 0);
        assertThat(dragMoves(1, true)).isFalse();
        // Pressed beside the slots.
        pressMoves(true, false, SlotSweep.NO_SLOT);
        assertThat(dragMoves(1, true)).isFalse();
    }

    @Test
    void aNewPressEndsTheSweep() {
        module.setEnabled(true);
        pressMoves(true, false, 0);
        assertThat(dragMoves(1, true)).isTrue();
        pressMoves(false, false, 7);
        assertThat(dragMoves(2, true)).isFalse();
    }

    @Test
    void offMovesNothing() {
        pressMoves(true, false, 0);
        assertThat(dragMoves(1, true)).isFalse();
    }
}
