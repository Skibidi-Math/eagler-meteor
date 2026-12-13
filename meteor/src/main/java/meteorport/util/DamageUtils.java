package meteorport.util;

import meteorport.game.BlockStateView;
import meteorport.game.EntityView;
import meteorport.game.WorldView;

/**
 * Explosion damage, Meteor's DamageUtils: the vanilla blast formula on the port's primitive
 * inputs, so CrystalAura and friends rank positions without touching game types.
 *
 * <p>The exposure term samples the world's blocks along a few rays from the target's box to the
 * blast. It's a slightly rougher version of the game's own sampling: damage can differ by a few
 * percent from what the server computes, so modules treat the results as a ranking, not a promise.
 */
public final class DamageUtils {

    /** The blast power of an end crystal (vanilla's explosion strength). */
    public static final float CRYSTAL_POWER = 6.0f;
    /** The blast power of a bed or respawn anchor going off in the wrong dimension. */
    public static final float BED_POWER = 5.0f;

    private DamageUtils() {}

    /**
     * The damage an explosion at {@code srcX, srcY, srcZ} deals to {@code target}, before armor
     * reduction. {@code power} is the blast's strength (see the constants above).
     */
    public static double explosionDamage(
            WorldView world, EntityView target, double srcX, double srcY, double srcZ, double power) {
        double centerX = target.x();
        double centerY = target.y() + target.eyeHeight() * 0.5;
        double centerZ = target.z();
        double dx = centerX - srcX;
        double dy = centerY - srcY;
        double dz = centerZ - srcZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double radius = 2.0 * power;
        if (distance > radius) {
            return 0.0;
        }
        if (distance < 0.0001) {
            distance = 0.0001;
        }
        double exposure = exposure(world, target, srcX, srcY, srcZ);
        double impact = (1.0 - distance / radius) * exposure;
        return (impact * impact + impact) / 2.0 * 7.0 * power * 2.0 + 1.0;
    }

    /**
     * {@link #explosionDamage} reduced by armor and blast protection, the way the server applies
     * it. {@code armorPoints} and {@code toughness} are the target's totals; {@code
     * blastProtectionLevels} is their sum of Blast Protection levels.
     */
    public static double withArmor(double damage, double armorPoints, double toughness, int blastProtectionLevels) {
        double reduced = damage
                * (1.0
                        - Math.min(20.0, Math.max(armorPoints / 5.0, armorPoints - damage / (2.0 + toughness / 4.0)))
                                / 25.0);
        double protection = Math.min(20.0, blastProtectionLevels * 2) / 25.0;
        return Math.max(0.0, reduced * (1.0 - protection));
    }

    /**
     * How much of the blast reaches {@code target}: the share of corner rays from its box to the
     * source that meet no solid block. 0 to 1; 1 when the world is absent.
     */
    public static double exposure(WorldView world, EntityView target, double srcX, double srcY, double srcZ) {
        if (world == null) {
            return 1.0;
        }
        double half = Math.max(0.3, target.boxWidth());
        double[] xs = {target.x() - half, target.x() + half};
        double[] ys = {target.y() + 0.1, target.y() + target.eyeHeight() * 0.8};
        double[] zs = {target.z() - half, target.z() + half};
        int rays = 0;
        int clear = 0;
        for (double x : xs) {
            for (double y : ys) {
                for (double z : zs) {
                    rays++;
                    if (pathClear(world, x, y, z, srcX, srcY, srcZ)) {
                        clear++;
                    }
                }
            }
        }
        return rays == 0 ? 1.0 : (double) clear / rays;
    }

    private static boolean pathClear(
            WorldView world, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double steps = Math.ceil(distance / 0.4);
        if (steps < 1) {
            return true;
        }
        double stepX = dx / steps;
        double stepY = dy / steps;
        double stepZ = dz / steps;
        for (int i = 1; i < steps; i++) {
            BlockStateView block = world.block(fromX + stepX * i, fromY + stepY * i, fromZ + stepZ * i);
            if (block.isSolid() && block.isFullCube()) {
                return false;
            }
        }
        return true;
    }
}
