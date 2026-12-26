package meteorport.features.dropall;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * DropAll: drops every item in your inventory, one slot at a time - DupersUnited's InvDrop.
 *
 * <p>Every {@code delay} milliseconds the next non-empty slot's whole stack goes on the ground
 * as the mod's own THROW click on your inventory menu (button 1, the whole stack), skipping
 * empty slots without spending the delay. The hotbar goes first ({@code Hotbar only}
 * stops after it); when the walk ends, the armor rows and the offhand go in one
 * tick when their settings say so, exactly the mod's ending, and the module turns itself off.
 */
public final class DropAll extends MeteorModule {

    /** The player inventory's slots the walk covers: 0-8 hotbar, 9-35 main, 36-39 armor, 40 offhand. */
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

    public DropAll() {
        super("dropall", "Drop All", "Drops every item in your inventory, one slot at a time.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.JOIN, (JoinListener) server -> turnOff());
    }

    /** A drop left running is not resumed on the next join. */
    private void turnOff() {
        if (isEnabled()) {
            toggle();
        }
    }

    @Override
    protected void onEnable() {
        slot = 0;
        nextDropAtMs = 0;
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
        int end = hotbarOnly.get() ? 9 : MAIN_SLOTS;
        // Empty slots cost nothing: the walk skips them until it finds a stack to drop.
        while (slot < end && self.slot(slot).empty()) {
            slot++;
        }
        if (slot < end) {
            throwSlot(game, slot);
            slot++;
            nextDropAtMs = now + delay.get();
            return;
        }
        // The ending is the mod's: the armor rows and the offhand all go in one tick.
        if (!hotbarOnly.get() && dropArmour.get()) {
            for (int armor = ARMOR_START; armor < ARMOR_END; armor++) {
                if (!self.slot(armor).empty()) {
                    throwSlot(game, armor);
                }
            }
        }
        if (dropOffhand.get() && !self.slot(OFFHAND).empty()) {
            throwSlot(game, OFFHAND);
        }
        toggle();
    }

    /**
     * The mod's drop: a THROW click with button 1 on the inventory menu's slot for the player
     * slot, the whole stack on the ground. The menu's slot order differs from the inventory's:
     * the hotbar sits at 36-44, the armor at 5-8, the offhand at 45.
     */
    private void throwSlot(MeteorGame game, int playerSlot) {
        int menuSlot;
        if (playerSlot < 9) {
            menuSlot = 36 + playerSlot;
        } else if (playerSlot < MAIN_SLOTS) {
            menuSlot = playerSlot;
        } else if (playerSlot < ARMOR_END) {
            menuSlot = 5 + (playerSlot - ARMOR_START);
        } else {
            menuSlot = 45;
        }
        game.sendClickSlot(-1, -1, menuSlot, 1, "throw");
    }

    /** The slot the walk is on, for the module list. */
    public int slot() {
        return slot;
    }
}
