package meteorport.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import meteorport.MeteorGame;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * Entity searching and filtering, Meteor's EntityUtils: the target lists KillAura and friends pick
 * from, and the sight checks they aim by.
 */
public final class EntityUtils {

    private EntityUtils() {}

    /**
     * The entities passing {@code filter} within {@code range} of the player, nearest first.
     * Empty when there's no world or no player yet.
     */
    public static List<EntityView> targets(MeteorGame game, double range, Predicate<EntityView> filter) {
        SelfView self = game.self();
        if (self == null) {
            return new ArrayList<>();
        }
        List<EntityView> found = new ArrayList<>();
        for (EntityView entity : game.entities()) {
            if (entity.dead() || entity.isArmorStand()) {
                continue;
            }
            if (entity.distanceTo(self.x(), self.y(), self.z()) > range) {
                continue;
            }
            if (FriendSystem.isFriend(entity.name())) {
                continue;
            }
            if (filter.test(entity)) {
                found.add(entity);
            }
        }
        found.sort((a, b) -> {
            double da = a.distanceTo(self.x(), self.y(), self.z());
            double db = b.distanceTo(self.x(), self.y(), self.z());
            return Double.compare(da, db);
        });
        return found;
    }

    /** The combat target filter, Meteor's default: living things with health, by group toggles. */
    public static boolean combatTarget(
            EntityView entity, boolean players, boolean animals, boolean monsters, boolean others) {
        if (!entity.isLiving() || entity.dead()) {
            return false;
        }
        if (entity.health() <= 0) {
            return false;
        }
        if (entity.isPlayer()) {
            return players;
        }
        if (entity.isHostile()) {
            return monsters;
        }
        if (entity.isPassive()) {
            return animals;
        }
        return others;
    }

    /**
     * Whether the player's eyes see {@code entity}: a clear line to its head or its feet. False
     * without a world.
     */
    public static boolean isVisible(WorldView world, SelfView self, EntityView entity) {
        if (world == null) {
            return false;
        }
        double dx = entity.x() - self.x();
        double dz = entity.z() - self.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 0.001) {
            horizontal = 0.001;
        }
        return clearLine(
                        world, self.x(), self.eyeY(), self.z(), entity.x(), entity.y() + entity.eyeHeight(), entity.z())
                || clearLine(world, self.x(), self.eyeY(), self.z(), entity.x(), entity.y() + 0.2, entity.z());
    }

    private static boolean clearLine(
            WorldView world, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double distX = toX - fromX;
        double distY = toY - fromY;
        double distZ = toZ - fromZ;
        double distance = Math.sqrt(distX * distX + distY * distY + distZ * distZ);
        if (distance < 0.001) {
            return true;
        }
        meteorport.game.HitView hit = world.raycast(fromX, fromY, fromZ, distX, distY, distZ, distance);
        return "miss".equals(hit.kind());
    }

    /** The y the box's top sits at. */
    public static double boxTop(EntityView entity) {
        return entity.y() + entity.eyeHeight();
    }

    /** The closest entity to {@code point}, or null. */
    public static @Nullable EntityView closest(MeteorGame game, double x, double y, double z, double range) {
        EntityView best = null;
        double bestDistance = range;
        for (EntityView entity : game.entities()) {
            if (entity.dead()) {
                continue;
            }
            double distance = entity.distanceTo(x, y, z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }
}
