package meteorport.features.automount;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.EntityUtils;
import meteorport.util.Rotations;

/**
 * Auto Mount: mounts the rideable entities you walk past.
 *
 * <p>The port watches for a rideable entity in range, turns toward it through the rotations
 * manager, and uses the held item with the crosshair on the animal, which the adapter resolves
 * as the entity interaction. Group toggles stand in for Meteor's rideable-entity list; the
 * module skips riding while sneaking.
 *
 * <p>Known gaps against Meteor 1:1: the saddle check needs entity equipment reads
 * (docs/meteor/PATCHES.md, P-17; Meteor asks {@code Mob.isSaddled()}), so the module mounts
 * unsaddled animals too; the spawn-egg guard rides on the held item's id instead of the item
 * class.
 */
public final class AutoMount extends MeteorModule {

    private boolean saddleWarned;

    private final BooleanSetting horses = settings()
            .bool("horses", "Horses", true)
            .describedAs("Horses, donkeys, mules, camels and their skeleton and zombie kin.");
    private final BooleanSetting pigs = settings().bool("pigs", "Pigs", true);
    private final BooleanSetting striders = settings().bool("striders", "Striders", true);
    private final BooleanSetting llamas = settings().bool("llamas", "Llamas", true);
    private final IntSetting range =
            settings().integer("range", "Range", 1, 6, 4).describedAs("How far away a rideable entity may be.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Turns toward the entity it mounts.");
    private final BooleanSetting checkSaddle = settings()
            .bool("check-saddle", "Check saddle", false)
            .describedAs(
                    "Only mounts animals the port can't verify carry a saddle; needs entity equipment reads (P-17).");

    public AutoMount() {
        super("automount", "Auto Mount", "Automatically mounts rideable entities.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        saddleWarned = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || self.sneaking()) {
            return;
        }
        if (self.heldItemId().endsWith("spawn_egg")) {
            return;
        }
        if (checkSaddle.get() && !saddleWarned) {
            saddleWarned = true;
            warning(
                    "The saddle check needs entity equipment reads (docs/meteor/PATCHES.md, P-17); mounting unsaddled animals too.");
        }

        List<EntityView> rideable = EntityUtils.targets(
                game,
                range.get(),
                entity -> entity.isLiving()
                        && !entity.dead()
                        && isRideable(entity)
                        // the mount you're riding sits at ~distance 0; Meteor returns when mounted,
                        // and the facade has no vehicle flag, so distance is the stand-in.
                        && entity.distanceTo(self.x(), self.y(), self.z()) > 1.5);
        for (EntityView entity : rideable) {
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), entity);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_LOW, 2, false);
            }
            self.useItem();
            self.swingHand(false);
            return;
        }
    }

    private boolean isRideable(EntityView entity) {
        String type = entity.type();
        if (pigs.get() && type.equals("minecraft:pig")) {
            return true;
        }
        if (striders.get() && type.equals("minecraft:strider")) {
            return true;
        }
        if (llamas.get() && (type.equals("minecraft:llama") || type.equals("minecraft:trader_llama"))) {
            return true;
        }
        if (horses.get()) {
            return switch (type) {
                case "minecraft:horse",
                        "minecraft:donkey",
                        "minecraft:mule",
                        "minecraft:camel",
                        "minecraft:skeleton_horse",
                        "minecraft:zombie_horse" -> true;
                default -> false;
            };
        }
        return false;
    }
}
