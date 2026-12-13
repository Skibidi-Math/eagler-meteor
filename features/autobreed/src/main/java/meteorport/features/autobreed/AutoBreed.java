package meteorport.features.autobreed;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Auto Breed: feeds the animals around you so they enter love mode.
 *
 * <p>The port finds a passive animal in range, selects the first hotbar slot holding that
 * animal's breeding food (wheat for cows and sheep, seeds for chickens, carrots for pigs and so
 * on - each vanilla animal's own item), turns toward it through the rotations manager, and uses
 * the held item the tick after the rotation is queued, so the interaction resolves against the
 * animal. A bounded table remembers which animals were fed and for how long, and continuous mode
 * re-feeds them after the interval.
 *
 * <p>Known gaps against Meteor 1:1: the entity list becomes the port's passive-animal filter
 * (no per-type whitelist), the baby/adult filter needs entity age reads (docs/meteor/PATCHES.md,
 * P-17, Meteor's Entity age access), so both ages are fed, and animals whose food the facade can't
 * name (flowers for bees, buckets for axolotls) are skipped.
 */
public final class AutoBreed extends MeteorModule {

    private static final int REMEMBERED = 64;

    private final IntSetting range =
            settings().integer("range", "Range", 1, 6, 5).describedAs("How far away an animal may be.");
    private final BooleanSetting continuous = settings()
            .bool("continuous-breeding", "Continuous breeding", false)
            .describedAs("Feeds the same animal again after the interval.");
    private final IntSetting interval = settings()
            .integer("breeding-interval", "Interval (ticks)", 20, 24000, 6600)
            .describedAs("Ticks between re-feeding an animal; 6600 is love mode plus the cooldown.")
            .visibleWhen(continuous::get);

    private final int[] fedIds = new int[REMEMBERED];
    private final int[] fedTicks = new int[REMEMBERED];
    private int tickCounter;
    private int pendingId = -1;
    private int pendingSlot = -1;
    private int pendingTicks;

    public AutoBreed() {
        super("autobreed", "Auto Breed", "Automatically breeds the animals around you.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        java.util.Arrays.fill(fedIds, -1);
        tickCounter = 0;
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
        tickCounter++;

        // The queued rotation needs a tick to reach the movement packets before the use resolves.
        if (pendingSlot >= 0) {
            if (--pendingTicks <= 0) {
                InvUtils.select(self, pendingSlot);
                self.useItem();
                self.swingHand(false);
                remember(pendingId);
                pendingSlot = -1;
            }
            return;
        }

        List<EntityView> animals = EntityUtils.targets(
                game, range.get(), entity -> entity.isPassive() && entity.isLiving() && !entity.dead());
        for (EntityView animal : animals) {
            if (recentlyFed(animal.id())) {
                continue;
            }
            String food = foodFor(animal.type());
            if (food == null) {
                continue;
            }
            int foodSlot = findFood(self, food);
            if (foodSlot < 0) {
                continue;
            }
            Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), animal);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 2, false);
            pendingId = animal.id();
            pendingSlot = foodSlot;
            pendingTicks = 1;
            return;
        }
    }

    /** The breeding food for an animal type, or null when this port can't name it. */
    private static String foodFor(String type) {
        if (type.contains("cow") || type.contains("sheep") || type.contains("goat") || type.contains("mooshroom")) {
            return "minecraft:wheat";
        }
        if (type.contains("chicken")) {
            return "minecraft:wheat_seeds";
        }
        if (type.contains("pig") || type.contains("rabbit")) {
            return "minecraft:carrot";
        }
        if (type.contains("horse") || type.contains("donkey") || type.contains("mule")) {
            return "minecraft:golden_carrot";
        }
        if (type.contains("cat") || type.contains("ocelot")) {
            return "minecraft:cod";
        }
        if (type.contains("wolf")) {
            return "minecraft:beef";
        }
        if (type.contains("llama")) {
            return "minecraft:hay_block";
        }
        if (type.contains("fox")) {
            return "minecraft:sweet_berries";
        }
        if (type.contains("panda")) {
            return "minecraft:bamboo";
        }
        if (type.contains("turtle")) {
            return "minecraft:seagrass";
        }
        if (type.contains("hoglin")) {
            return "minecraft:crimson_fungus";
        }
        if (type.contains("strider")) {
            return "minecraft:warped_fungus";
        }
        if (type.contains("frog")) {
            return "minecraft:slime_ball";
        }
        if (type.contains("armadillo")) {
            return "minecraft:spider_eye";
        }
        return null; // bees' flowers, axolotls' buckets and the rest the facade can't name
    }

    private int findFood(SelfView self, String itemId) {
        for (int i = 0; i < 9; i++) {
            if (!self.slot(i).empty() && self.slot(i).itemId().equals(itemId)) {
                return i;
            }
        }
        return -1;
    }

    private boolean recentlyFed(int id) {
        for (int i = 0; i < REMEMBERED; i++) {
            if (fedIds[i] == id) {
                if (!continuous.get() || tickCounter - fedTicks[i] < interval.get()) {
                    return true;
                }
                fedIds[i] = -1;
            }
        }
        return false;
    }

    private void remember(int id) {
        for (int i = 0; i < REMEMBERED; i++) {
            if (fedIds[i] == id) {
                fedTicks[i] = tickCounter;
                return;
            }
        }
        int slot = tickCounter % REMEMBERED;
        fedIds[slot] = id;
        fedTicks[slot] = tickCounter;
    }
}
