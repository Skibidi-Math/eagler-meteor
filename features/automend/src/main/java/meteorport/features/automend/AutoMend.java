package meteorport.features.automend;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * AutoMend: automatically replaces items in your offhand with mending when fully repaired.
 *
 * <p>While the offhand holds an item that still has damage to mend, the module waits. Once it's
 * fully repaired (or doesn't have mending and the force setting says so), the next damaged item
 * with mending from the hotbar and main inventory is swapped into the offhand. With auto-disable
 * the module turns itself off once everything is mended, putting the offhand's item away first.
 *
 * <p>Known gap against Meteor 1:1: the blacklist is one string of item ids separated by commas
 * until the settings screen renders text lists; everything else works through the slot views.
 */
public final class AutoMend extends MeteorModule {

    private static final String MENDING = "minecraft:mending";
    private static final int OFFHAND = 40;

    /** Splits the blacklist; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private final StringSetting blacklist = settings()
            .add(new StringSetting("blacklist", "Blacklist", ""))
            .describedAs("Item ids never to mend, separated by commas.");
    private final BooleanSetting force = settings()
            .bool("force", "Force", false)
            .describedAs("Replaces the offhand even when it holds something without mending.");
    private final BooleanSetting autoDisable = settings().bool("auto-disable", "Auto disable", true);

    private boolean didMove;

    public AutoMend() {
        super("automend", "Auto Mend", "Automatically mends your tools from your offhand.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        didMove = false;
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

        if (shouldWait(self)) {
            return;
        }

        int slot = findSlot(self);
        if (slot == -1) {
            if (autoDisable.get()) {
                if (didMove) {
                    int empty = findEmpty(self);
                    if (empty != -1) {
                        self.swapSlots(OFFHAND, empty);
                    }
                }
                info("Repaired all items, disabling");
                setEnabled(false);
            }
            return;
        }

        self.swapSlots(slot, OFFHAND);
        didMove = true;
    }

    /** Whether the offhand still has work: a damaged mending item, or anything while not forcing. */
    private boolean shouldWait(SelfView self) {
        SlotView offhand = self.slot(OFFHAND);
        if (offhand.empty()) {
            return false;
        }
        if (offhand.enchantments().contains(MENDING)) {
            return offhand.damage() != 0;
        }
        return !force.get();
    }

    /** The first hotbar or main-inventory slot with a damaged, mending, unblacklisted item. */
    private int findSlot(SelfView self) {
        for (int i = 0; i < 36; i++) {
            SlotView stack = self.slot(i);
            if (stack.empty() || stack.damage() <= 0) {
                continue;
            }
            if (!stack.enchantments().contains(MENDING)) {
                continue;
            }
            if (blacklisted(stack.itemId())) {
                continue;
            }
            return i;
        }
        return -1;
    }

    private int findEmpty(SelfView self) {
        for (int i = 0; i < 36; i++) {
            if (self.slot(i).empty()) {
                return i;
            }
        }
        return -1;
    }

    @SuppressWarnings("StringSplitter")
    private boolean blacklisted(String itemId) {
        for (String id : LIST_SPLIT.split(blacklist.get())) {
            if (!id.isBlank() && itemId.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }
}
