package meteorport.features.dropall;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.util.InvUtils;

/**
 * DropAll: drops every item in your inventory, one slot at a time - DupersUnited's InvDrop.
 *
 * <p>Every {@code delay} milliseconds the next non-empty slot's whole stack goes on the ground,
 * the inventory menu's own throw (button 1), in the mod's order: the main inventory 0-35 first
 * ({@code Hotbar only} narrows to 0-8), then the armor rows and the offhand when their settings
 * say so. The last drop turns the module off.
 */
public final class DropAll extends MeteorModule {

    /** The player inventory's slots the mod walks: 0-35 items, 36-39 armor, 40 offhand. */
    static final int MAIN_SLOTS = 36;

    static final int ARMOR_START = 36;
    static final int ARMOR_END = 40;
    static final int OFFHAND = 40;

    private final IntSetting delay =
            settings().integer("delay", "Delay (ms)", 0, 1000, 500).describedAs("The pause between two drops.");
    private final BooleanSetting dropArmour = settings()
            .add(new BooleanSetting("drop-armour", "Drop Armour", false))
            .describedAs("The four armor rows go too.");
    private final BooleanSetting dropOffhand = settings()
            .add(new BooleanSetting("drop-offhand", "Drop Offhand", false))
            .describedAs("The offhand goes too.");
    private final BooleanSetting hotbarOnly = settings()
            .add(new BooleanSetting("hotbar-only", "Hotbar Only", false))
            .describedAs("Only the hotbar's nine slots.");

    private int slot;
    private long nextDropAtMs;
    private boolean done;

    public DropAll() {
        super("dropall", "Drop All", "Drops every item in your inventory, one slot at a time.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        slot = 0;
        nextDropAtMs = 0;
        done = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null) {
            toggle();
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextDropAtMs) {
            return;
        }
        nextDropAtMs = now + delay.get();
        int end = hotbarOnly.get() ? 9 : MAIN_SLOTS;
        if (slot < end) {
            if (!self.slot(slot).empty()) {
                InvUtils.drop(self, slot, true);
            }
            slot++;
            return;
        }
        if (dropArmour.get() && slot < ARMOR_END) {
            if (!self.slot(slot).empty()) {
                InvUtils.drop(self, slot, true);
            }
            slot++;
            return;
        }
        if (dropOffhand.get() && slot == OFFHAND) {
            if (!self.slot(OFFHAND).empty()) {
                InvUtils.drop(self, OFFHAND, true);
            }
            slot++;
            return;
        }
        if (!done) {
            done = true;
            toggle();
        }
    }

    /** The slot the walk is on, for the module list. */
    public int slot() {
        return slot;
    }
}
