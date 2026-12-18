package meteorport.features.flamethrower;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Flamethrower: ignites every alive piece of food.
 *
 * <p>The port finds the nearest animal from the cookable groups, selects a hotbar slot holding
 * flint and steel (with the anti-break durability check), and lights the ground block under the
 * animal's feet the way vanilla ignites things - the game ignores a flint-and-steel use aimed at
 * an entity itself. The tick interval spaces the ignitions out.
 *
 * <p>Known gaps against Meteor 1:1: the put-out-fire rescue attacks the animal to end the burn
 * (Meteor hits it the same way); the entity group list becomes toggles; the exact baby filter
 * needs entity age reads (docs/meteor/PATCHES.md, P-17); animals standing over air or in water
 * can't be lit until the entity's own ground and wet flags are on the facade (P-17).
 */
public final class Flamethrower extends MeteorModule {

    private static final String FLINT_AND_STEEL = "minecraft:flint_and_steel";

    private boolean babyWarned;

    private final IntSetting distance =
            settings().integer("distance", "Distance", 1, 6, 5).describedAs("How far away an animal may be.");
    private final BooleanSetting antiBreak = settings()
            .bool("anti-break", "Anti break", false)
            .describedAs("Skips flint and steel one use from breaking.");
    private final BooleanSetting putOutFire = settings()
            .bool("put-out-fire", "Put out fire", true)
            .describedAs("Extinguishes the animal when it's nearly cooked.");
    private final BooleanSetting targetBabies = settings()
            .bool("target-babies", "Target babies", false)
            .describedAs("Port can't tell babies from adults (entity age reads, P-26); warning when on.");
    private final IntSetting tickInterval = settings().integer("tick-interval", "Tick interval", 1, 40, 5);
    private final BooleanSetting cookCows = settings().bool("cook-cows", "Cows and mooshrooms", true);
    private final BooleanSetting cookPigs = settings().bool("cook-pigs", "Pigs", true);
    private final BooleanSetting cookSheep = settings().bool("cook-sheep", "Sheep", true);
    private final BooleanSetting cookChickens = settings().bool("cook-chickens", "Chickens and rabbits", true);

    private int ticks;

    public Flamethrower() {
        super("flamethrower", "Flamethrower", "Ignites every alive piece of food.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        babyWarned = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }
        if (targetBabies.get() && !babyWarned) {
            babyWarned = true;
            warning(
                    "Baby animals can't be told from adults (entity age reads, docs/meteor/PATCHES.md, P-17); cooking everything.");
        }
        if (ticks++ % tickInterval.get() != 0) {
            return;
        }

        int steelSlot = findSteel(self);
        if (steelSlot < 0) {
            return;
        }

        List<EntityView> animals = EntityUtils.targets(
                game, distance.get(), entity -> entity.isLiving() && !entity.dead() && isCookable(entity));
        for (EntityView animal : animals) {
            if (putOutFire.get() && animal.onFire() && animal.health() <= animal.maxHealth() * 0.25f) {
                // Nearly cooked: end the burn the way Meteor does, with one hit.
                Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), animal);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 2, false);
                self.attack(animal.id());
                self.swingHand(false);
                return;
            }
            // Light the ground under the animal's feet: vanilla's flint and steel only takes blocks.
            int gx = (int) Math.floor(animal.x());
            int gz = (int) Math.floor(animal.z());
            int gy = (int) Math.floor(animal.y());
            int groundY = -1;
            for (int d = 0; d <= 2; d++) {
                if (!world.block(gx, gy - d, gz).isAir()) {
                    groundY = gy - d;
                    break;
                }
            }
            if (groundY < 0 || world.block(gx, groundY + 1, gz).isSolid()) {
                continue; // nothing to light, or a block already occupies the cell above the ground
            }
            InvUtils.select(self, steelSlot);
            Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), gx + 0.5, groundY + 1, gz + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 2, false);
            self.useBlock(gx, groundY, gz, "up", false);
            self.swingHand(false);
            return;
        }
    }

    private int findSteel(SelfView self) {
        for (int i = 0; i < 9; i++) {
            SlotView slot = self.slot(i);
            if (slot.empty() || !slot.itemId().equals(FLINT_AND_STEEL)) {
                continue;
            }
            if (antiBreak.get() && slot.maxDurability() > 0 && slot.durabilityLeft() <= 1) {
                continue;
            }
            return i;
        }
        return -1;
    }

    private boolean isCookable(EntityView entity) {
        return switch (entity.type()) {
            case "minecraft:cow", "minecraft:mooshroom" -> cookCows.get();
            case "minecraft:pig" -> cookPigs.get();
            case "minecraft:sheep", "minecraft:goat" -> cookSheep.get();
            case "minecraft:chicken", "minecraft:rabbit" -> cookChickens.get();
            default -> false;
        };
    }
}
