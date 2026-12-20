package incari.features.shiftdrag;

import incari.framework.Category;
import incari.framework.Module;
import incari.framework.event.Events;
import incari.framework.event.SlotSweep;

/**
 * Shift Drag: with Shift held as the left button goes down on a slot, every other slot the pointer
 * then sweeps over is quick-moved too, as if Shift+clicked, until the button comes up. The game
 * quick-moves the slot pressed on; the slot's own rule says where each stack goes, so sweeping a
 * chest's slots empties them into the inventory and sweeping the inventory fills the chest.
 *
 * <p>Without Shift at the press, or with items on the pointer, the game's own drags (one item a
 * slot, or the stack split evenly) are left alone. Each slot is moved once as the pointer enters
 * it, and empty slots are skipped: every move is an ordinary Shift+click to the server.
 */
public final class ShiftDrag extends Module {

    /** Whether the press that's held started a sweep. */
    private boolean sweeping;

    /** The slot the pointer was last over during the sweep, so each is moved once as it's entered. */
    private int lastSlot = SlotSweep.NO_SLOT;

    /** Shift Drag, off until the player turns it on. */
    public ShiftDrag() {
        super(
                "shiftdrag",
                "Shift Drag",
                "Hold Shift and drag across slots to move each stack, as Shift+click does.",
                Category.UTILITY);
        on(Events.SLOT_SWEEP, this::onSweep);
    }

    @Override
    protected void onDisable() {
        sweeping = false;
        lastSlot = SlotSweep.NO_SLOT;
    }

    private void onSweep(SlotSweep sweep) {
        int slot = sweep.slot();
        if (sweep.press()) {
            // The game quick-moves the pressed slot itself; a sweep starts only from a slot, with
            // Shift down and nothing on the pointer (else it's the game's drag).
            sweeping = sweep.shiftDown() && !sweep.carrying() && slot != SlotSweep.NO_SLOT;
            lastSlot = slot;
            return;
        }
        if (!sweeping || sweep.carrying() || slot == SlotSweep.NO_SLOT || slot == lastSlot) {
            return;
        }
        lastSlot = slot;
        if (sweep.slotHasItem()) {
            sweep.quickMove();
        }
    }
}
