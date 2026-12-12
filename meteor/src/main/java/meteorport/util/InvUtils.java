package meteorport.util;

import meteorport.game.SelfView;
import meteorport.game.SlotView;
import org.jspecify.annotations.Nullable;

/**
 * Inventory actions and searches, Meteor's InvUtils. Slot indexes are the player inventory's: 0-8
 * hotbar, 9-35 main, 36-39 armor, 40 offhand. Every action goes through the game's own inventory
 * handling by way of the adapter, so the server sees exactly what a player clicking would send.
 */
public final class InvUtils {

    private InvUtils() {}

    /** Selects a hotbar slot. */
    public static void select(SelfView self, int hotbarIndex) {
        self.setSelectedSlot(hotbarIndex);
    }

    /** Swaps two slots' contents. */
    public static void move(SelfView self, int from, int to) {
        self.swapSlots(from, to);
    }

    /** Drops a slot's contents. */
    public static void drop(SelfView self, int index, boolean all) {
        self.dropSlot(index, all);
    }

    /** The first hotbar slot (0-8) holding {@code itemId}, or -1. */
    public static int findHotbar(SelfView self, String itemId) {
        return find(self, 0, 9, itemId);
    }

    /** The first main-inventory slot (9-35) holding {@code itemId}, or -1. */
    public static int findInventory(SelfView self, String itemId) {
        return find(self, 9, 36, itemId);
    }

    /** The first slot in {@code [from, to)} holding {@code itemId}, or -1. */
    public static int find(SelfView self, int from, int to, String itemId) {
        for (int i = from; i < to; i++) {
            SlotView slot = self.slot(i);
            if (!slot.empty() && slot.itemId().equals(itemId)) {
                return i;
            }
        }
        return -1;
    }

    /** Whether the player holds {@code itemId} in the hotbar slot in use. */
    public static boolean holding(SelfView self, String itemId) {
        return self.heldItemId().equals(itemId);
    }

    /**
     * Selects a hotbar slot holding {@code itemId} and remembers the slot in use against {@code
     * owner} (pass {@code this}): returns the slot that was selected before, or -1 when the item
     * isn't in the hotbar. The memory is per owner, so interleaved modules can't restore each
     * other into the wrong slot (Auto Tool's pattern).
     */
    public static int selectItem(Object owner, SelfView self, String itemId) {
        int index = findHotbar(self, itemId);
        if (index < 0) {
            return -1;
        }
        int saved = self.selectedSlot();
        if (index != saved) {
            self.setSelectedSlot(index);
        }
        PREVIOUS.put(owner, saved);
        return saved;
    }

    /** Puts back the slot {@link #selectItem} saved for {@code owner}. */
    public static void restore(Object owner, SelfView self) {
        Integer saved = PREVIOUS.remove(owner);
        if (saved != null && saved >= 0 && saved != self.selectedSlot()) {
            self.setSelectedSlot(saved);
        }
    }

    /** Whether an armor slot (36-39) is empty. */
    public static boolean armorEmpty(SelfView self, int armorSlot) {
        return self.slot(armorSlot).empty();
    }

    private static final java.util.Map<Object, Integer> PREVIOUS = new java.util.HashMap<>();
}
