package incari.client.modules;

import incari.framework.ModuleSystem;
import incari.framework.event.Events;
import incari.framework.event.SlotSweep;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The slot sweep event ({@link Events#SLOT_SWEEP}): the left button over a container screen's slots,
 * pressed or dragged, and the quick moves a module asks for (Shift Drag). Game thread, as the mouse
 * moves.
 */
public final class ModuleSlots {

    private static final SlotSweep SWEEP = new SlotSweep();

    private ModuleSlots() {}

    /** Hook ({@code AbstractContainerScreen.mouseClicked}): a press, before the game handles it. */
    public static void press(MouseButtonEvent event, @Nullable SlotWidget hovered, ItemStack carried) {
        if (event.isLeftMouse()) {
            fire(true, event, hovered, carried);
        }
    }

    /**
     * Hook ({@code AbstractContainerScreen.mouseDragged}): the slot to quick-move as the pointer
     * drags over it, or null to leave the drag to the game.
     */
    public static @Nullable SlotWidget sweep(MouseButtonEvent event, @Nullable SlotWidget hovered, ItemStack carried) {
        if (!event.isLeftMouse() || !fire(false, event, hovered, carried)) {
            return null;
        }
        return hovered;
    }

    /** Fires the event; whether a listener asked to quick-move a slot that may be. */
    private static boolean fire(
            boolean press, MouseButtonEvent event, @Nullable SlotWidget hovered, ItemStack carried) {
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.SLOT_SWEEP) == 0) {
            return false;
        }
        Slot slot = hovered == null ? null : hovered.slot();
        // The creative inventory's delete slot reads the item grid's first item; Shift+clicking it
        // empties the whole inventory, so a sweep never sees it.
        int id = SlotSweep.NO_SLOT;
        boolean hasItem = false;
        if (slot != null && slot.getSection() != Slot.Section.DESTROY_ITEM) {
            id = slot.index;
            hasItem = slot.hasItem();
        }
        SWEEP.reset(press, event.hasShiftDown(), !carried.isEmpty(), id, hasItem);
        system.events().fireSlotSweep(SWEEP);
        return id != SlotSweep.NO_SLOT && !press && SWEEP.quickMoveAsked();
    }
}
