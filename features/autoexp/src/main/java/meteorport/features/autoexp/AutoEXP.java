package meteorport.features.autoexp;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;

/**
 * Auto EXP: repairs your armor with experience bottles, Meteor's mending module.
 *
 * <p>Each tick the port checks the armor slots; the piece with the least durability percentage
 * below the minimum gets mended: the hotbar's experience bottles are selected and thrown until
 * the piece reaches the maximum or the bottles run out, then the old slot comes back. Only-while-
 * standing matches Meteor's ground check so bottles don't spill while moving.
 */
public final class AutoEXP extends MeteorModule {

    private static final String BOTTLE = "minecraft:experience_bottle";

    private final IntSetting minThreshold = settings()
            .integer("min-threshold", "Start mending at (%)", 0, 100, 30)
            .describedAs("Mend an armor piece once it falls under this durability percent.");
    private final IntSetting maxThreshold = settings()
            .integer("max-threshold", "Stop mending at (%)", 0, 100, 100)
            .describedAs("Stop throwing once the piece reaches this durability percent.");
    private final BooleanSetting onlyGround = settings()
            .bool("only-ground", "Only while standing", true)
            .describedAs("Throws no bottles while moving, so none spill.");

    private int restoreSlot = -1;

    public AutoEXP() {
        super("autoexp", "Auto EXP", "Repairs your armor with experience bottles.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            restore();
            return;
        }
        if (onlyGround.get() && !self.onGround()) {
            return;
        }

        // Meteor mends only mending armor and stops at its max threshold; the facade's
        // slots carry enchantments, so the mending check runs on the weakest piece.
        int weakest = weakestArmor(self, minThreshold.get());
        if (weakest < 0) {
            restore();
            return;
        }
        double weakestPercent = weakestPercent(self, weakest);
        if (weakestPercent >= maxThreshold.get()) {
            restore();
            return;
        }
        if (!self.slot(weakest).enchantments().contains("minecraft:mending")) {
            restore();
            return;
        }

        if (restoreSlot < 0) {
            restoreSlot = self.selectedSlot();
        }
        int bottle = InvUtils.selectItem(this, self, BOTTLE);
        if (bottle < 0) {
            restore();
            return;
        }
        self.useItem();
    }

    private void restore() {
        if (restoreSlot >= 0) {
            MeteorGame game = meteor();
            if (game != null && game.self() != null) {
                InvUtils.select(game.self(), restoreSlot);
            }
            restoreSlot = -1;
        }
    }

    /** The armor slot under the minimum with the least durability left, or -1. */
    static double weakestPercent(SelfView self, int slotIndex) {
        SlotView slot = self.slot(slotIndex);
        return 100.0 * slot.durabilityLeft() / slot.maxDurability();
    }

    static int weakestArmor(SelfView self, int minPercent) {
        int weakest = -1;
        double weakestPercent = minPercent;
        for (int i = 36; i <= 39; i++) {
            SlotView slot = self.slot(i);
            if (slot.empty() || slot.maxDurability() <= 0) {
                continue;
            }
            double percent = 100.0 * slot.durabilityLeft() / slot.maxDurability();
            if (percent < weakestPercent) {
                weakestPercent = percent;
                weakest = i;
            }
        }
        return weakest;
    }
}
