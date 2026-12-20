package incari.framework.event;

/** Receives {@link Events#SLOT_SWEEP}. */
@FunctionalInterface
public interface SlotSweepListener {

    /** The left button went down over a container screen, or the pointer moved while it's held. */
    void onSlotSweep(SlotSweep sweep);
}
