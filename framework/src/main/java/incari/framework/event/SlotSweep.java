package incari.framework.event;

/**
 * The left mouse button over a container screen's slots, as {@link Events#SLOT_SWEEP} hands it to
 * listeners: the press, or the pointer moving while it's held. A listener may ask for the slot
 * under the pointer to be quick-moved, as Shift+click moves a stack. One object, reused.
 */
public final class SlotSweep {

    /** {@link #slot()} when the pointer is over no slot, or one that must not be quick-moved. */
    public static final int NO_SLOT = -1;

    private boolean press;
    private boolean shiftDown;
    private boolean carrying;
    private int slot = NO_SLOT;
    private boolean slotHasItem;
    private boolean quickMove;

    /** The game's side: this press or drag, before the listeners run. */
    public void reset(boolean press, boolean shiftDown, boolean carrying, int slot, boolean slotHasItem) {
        this.press = press;
        this.shiftDown = shiftDown;
        this.carrying = carrying;
        this.slot = slot;
        this.slotHasItem = slotHasItem;
        this.quickMove = false;
    }

    /** True for the button going down; false for the pointer moving while it's held. */
    public boolean press() {
        return press;
    }

    /** Whether Shift is held. */
    public boolean shiftDown() {
        return shiftDown;
    }

    /** Whether the pointer carries items (then the game's own drag spreads them). */
    public boolean carrying() {
        return carrying;
    }

    /** The slot under the pointer, an id for this screen's slots, or {@link #NO_SLOT}. */
    public int slot() {
        return slot;
    }

    /** Whether that slot holds anything. */
    public boolean slotHasItem() {
        return slotHasItem;
    }

    /** Quick-moves the slot under the pointer, as Shift+click does. Only while it moves (not on a press). */
    public void quickMove() {
        quickMove = true;
    }

    /** Whether a listener asked for the quick move. */
    public boolean quickMoveAsked() {
        return quickMove;
    }
}
