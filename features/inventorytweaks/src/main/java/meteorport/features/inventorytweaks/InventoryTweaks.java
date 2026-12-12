package meteorport.features.inventorytweaks;

import incari.framework.setting.ActionSetting;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;

/**
 * Inventory Tweaks: keeps your inventory sorted.
 *
 * <p>The port sorts the player's own inventory (hotbar plus main, slots 0-35) selection-sort
 * style: each pass puts the smallest item id (ties broken by count) into the next position with
 * one {@code InvUtils.move} swap, one move per sorting-delay tick, so the server sees a human
 * pace and nothing is lost. A sort runs when the settings screen's button is pressed or while
 * auto sort is on.
 *
 * <p>Known gaps against Meteor 1:1: container screens (steal/dump, chest sorting) need the
 * container hook (P-27); xcarry, anti-drop and auto-drop are click/scroll interceptors on
 * screens the facade doesn't expose; the middle-click trigger becomes the settings action plus
 * the auto-sort interval.
 */
public final class InventoryTweaks extends MeteorModule {

    private final BooleanSetting autoSort = settings().bool("auto-sort", "Auto sort", false)
            .describedAs("Sorts continuously while the module is on.");
    private final IntSetting autoSortInterval = settings().integer("auto-sort-interval", "Auto sort every (ticks)", 1, 200, 40)
            .describedAs("Ticks between automatic sorts.")
            .visibleWhen(autoSort::get);
    private final IntSetting sortingDelay = settings().integer("sorting-delay", "Sorting delay (ticks)", 0, 20, 1)
            .describedAs("Ticks between moves.");

    // The settings screen's Sort button: registers with the settings and starts a sort on the
    // next tick when pressed. No field needed; the settings screen keeps the reference.
    {
        settings().action("sort-now", "Sort now", "Sort", this::requestSort);
    }

    private int position;
    private int cooldown;
    private int interval;
    private boolean sorting;

    public InventoryTweaks() {
        super("inventorytweaks", "Inventory Tweaks", "Sorts your inventory.", MeteorCategory.MISC);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        position = 0;
        cooldown = 0;
        interval = 0;
        sorting = false;
    }

    /** The settings screen's button: starts a sort on the next tick. */
    private void requestSort() {
        sorting = true;
        position = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        if (!sorting) {
            if (autoSort.get() && ++interval >= autoSortInterval.get()) {
                interval = 0;
                sorting = true;
                position = 0;
            }
            return;
        }

        int best = -1;
        for (int i = position; i < 36; i++) {
            SlotView slot = self.slot(i);
            if (slot.empty()) {
                continue;
            }
            if (best < 0 || order(slot, self.slot(best)) < 0) {
                best = i;
            }
        }
        if (best < 0) {
            sorting = false;
            return;
        }
        if (best != position) {
            InvUtils.move(self, best, position);
        }
        position++;
        cooldown = Math.max(1, sortingDelay.get());
    }

    private int order(SlotView a, SlotView b) {
        int byId = a.itemId().compareTo(b.itemId());
        if (byId != 0) {
            return byId;
        }
        return Integer.compare(b.count(), a.count());
    }
}
