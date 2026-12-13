package meteorport.features.autoreplenish;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * AutoReplenish: automatically refills items in your hotbar, main hand, or offhand.
 *
 * <p>The port keeps what last tick's hotbar and offhand held. When a tracked stack drops to the
 * minimum count or empties, the biggest matching stack from the main inventory (and the hotbar
 * itself when the setting allows) is swapped into its place, one slot per delay tick. Unstackable
 * items are replaced when the setting is on, matched on their enchantments when same-enchants is.
 *
 * <p>Known gaps against Meteor 1:1: the excluded-items list is one string of item ids separated by
 * commas until text lists render; the facade's swap stands in for Meteor's inventory move (the two
 * stacks trade places instead of merging); and stackability is judged by the item being damageable
 * (P-31 item data) — undamageable unstackables like buckets aren't tracked as such yet.
 */
public final class AutoReplenish extends MeteorModule {

    private static final int OFFHAND = 40;

    /** Splits the excluded list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private final IntSetting minCount = settings().integer("min-count", "Min count", 1, 63, 8);
    private final IntSetting tickDelay = settings().integer("delay", "Delay (ticks)", 0, 20, 1);
    private final BooleanSetting offhand = settings().bool("offhand", "Offhand", true);
    private final BooleanSetting unstackable =
            settings().bool("unstackable", "Unstackable", true).describedAs("Replenish unstackable items.");
    private final BooleanSetting sameEnchants = settings()
            .bool("same-enchants", "Same enchants", true)
            .describedAs("Only replace unstackables with items that have the same enchants.");
    private final BooleanSetting searchHotbar = settings()
            .bool("search-hotbar", "Search hotbar", false)
            .describedAs("Combine stacks in your hotbar as a last resort.");
    private final StringSetting excludedItems = settings()
            .add(new StringSetting("excluded-items", "Excluded items", ""))
            .describedAs("Item ids never replenished, separated by commas.");

    /** What last tick's hotbar (0-8) and offhand (9) held. */
    private final String[] prevIds = new String[10];

    private final int[] prevCounts = new int[10];
    private int delayLeft;

    public AutoReplenish() {
        super(
                "autoreplenish",
                "Auto Replenish",
                "Automatically refills items in your hotbar or offhand.",
                MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null) {
            fillItems(game.self());
        }
        delayLeft = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }
        if (delayLeft > 0) {
            delayLeft--;
            return;
        }

        for (int i = 0; i < 9; i++) {
            checkSlot(self, i, i);
        }
        if (offhand.get()) {
            checkSlot(self, 9, OFFHAND);
        }
        delayLeft = tickDelay.get();
    }

    private void checkSlot(SelfView self, int tracked, int slot) {
        SlotView stack = self.slot(slot);
        String prevId = prevIds[tracked];
        int prevCount = prevCounts[tracked];
        prevIds[tracked] = stack.empty() ? "" : stack.itemId();
        prevCounts[tracked] = stack.count();

        if (prevId.isEmpty() || excluded(prevId) || excluded(stack.itemId())) {
            return;
        }

        String id = stack.empty() ? prevId : stack.itemId();
        boolean stackable = stack.empty() ? prevCount > 1 : stack.maxDurability() == 0;
        if (stackable && !stack.empty() && stack.count() > minCount.get()) {
            return;
        }
        if (!stackable && !(unstackable.get() && stack.empty())) {
            return;
        }

        int from = findItem(self, id, tracked, id, sameEnchants.get() && !stackable);
        if (from == -1 || from == self.selectedSlot()) {
            return;
        }
        if (from < 9 && from < slot && slot != OFFHAND) {
            // Hotbar to hotbar only towards the end, so the two slots don't trade forever.
            return;
        }
        self.swapSlots(from, slot);
        prevIds[tracked] = "";
        prevCounts[tracked] = 0;
        delayLeft = Math.max(0, tickDelay.get());
    }

    /** The slot with most of {@code id}, searching from the main inventory's end downwards. */
    private int findItem(SelfView self, String id, int excludedSlot, String referenceId, boolean needEnchants) {
        String enchants = needEnchants ? enchantsOf(self, referenceId) : null;
        int best = -1;
        int bestCount = 0;
        int from = searchHotbar.get() ? 0 : 9;
        for (int i = 35; i >= from; i--) {
            if (i == excludedSlot) {
                continue;
            }
            SlotView stack = self.slot(i);
            if (stack.empty() || !stack.itemId().equals(id)) {
                continue;
            }
            if (enchants != null && !stack.enchantments().equals(enchants)) {
                continue;
            }
            if (stack.count() > bestCount) {
                best = i;
                bestCount = stack.count();
                if (bestCount > minCount.get()) {
                    break;
                }
            }
        }
        return best;
    }

    private String enchantsOf(SelfView self, String id) {
        for (int i = 0; i < 41; i++) {
            SlotView stack = self.slot(i);
            if (!stack.empty() && stack.itemId().equals(id)) {
                return stack.enchantments();
            }
        }
        return "";
    }

    @SuppressWarnings("StringSplitter")
    private boolean excluded(String itemId) {
        for (String id : LIST_SPLIT.split(excludedItems.get())) {
            if (!id.isBlank() && itemId.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }

    private void fillItems(SelfView self) {
        for (int i = 0; i < 9; i++) {
            SlotView stack = self.slot(i);
            prevIds[i] = stack.empty() ? "" : stack.itemId();
            prevCounts[i] = stack.count();
        }
        SlotView off = self.slot(OFFHAND);
        prevIds[9] = off.empty() ? "" : off.itemId();
        prevCounts[9] = off.count();
    }
}
