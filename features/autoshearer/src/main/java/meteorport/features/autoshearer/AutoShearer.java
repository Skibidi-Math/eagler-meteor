package meteorport.features.autoshearer;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Auto Shearer: shears every sheep in reach.
 *
 * <p>The port finds the nearest sheep, picks a hotbar slot holding shears (with the anti-break
 * check on the shear's durability), turns toward the sheep through the rotations manager, and
 * uses the held item with the crosshair on the animal, which the adapter resolves as the entity
 * interaction.
 *
 * <p>Known gaps against Meteor 1:1: the sheared/baby check needs sheep state reads
 * (docs/meteor/PATCHES.md, P-17; Meteor asks {@code Sheep.isSheared()} and {@code isBaby()}), so
 * the module shears whichever sheep it meets and lets the server refuse the rest.
 */
public final class AutoShearer extends MeteorModule {

    private static final String SHEARS = "minecraft:shears";
    private static final String SHEEP = "minecraft:sheep";

    private final IntSetting distance =
            settings().integer("distance", "Distance", 1, 6, 5).describedAs("How far away a sheep may be.");
    private final BooleanSetting antiBreak =
            settings().bool("anti-break", "Anti break", false).describedAs("Skips shears one hit from breaking.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Turns toward the sheep being sheared.");

    public AutoShearer() {
        super("autoshearer", "Auto Shearer", "Automatically shears sheep.", MeteorCategory.WORLD);
        tickEveryTick();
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

        int shearSlot = findShears(self);
        if (shearSlot < 0) {
            return;
        }

        List<EntityView> sheep = EntityUtils.targets(
                game,
                distance.get(),
                entity -> entity.isLiving() && !entity.dead() && entity.type().equals(SHEEP));
        for (EntityView target : sheep) {
            InvUtils.select(self, shearSlot);
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), target);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 2, false);
            }
            self.useItem();
            self.swingHand(false);
            return;
        }
    }

    /** The first hotbar slot holding shears, respecting anti-break, or -1. */
    private int findShears(SelfView self) {
        for (int i = 0; i < 9; i++) {
            SlotView slot = self.slot(i);
            if (slot.empty() || !slot.itemId().equals(SHEARS)) {
                continue;
            }
            if (antiBreak.get() && slot.maxDurability() > 0 && slot.durabilityLeft() <= 1) {
                continue;
            }
            return i;
        }
        return -1;
    }
}
