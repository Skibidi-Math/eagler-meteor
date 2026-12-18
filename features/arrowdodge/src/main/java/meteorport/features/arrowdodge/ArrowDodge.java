package meteorport.features.arrowdodge;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.Utils;

/**
 * Arrow Dodge: moves you out of incoming arrows, Meteor's Arrow Dodge.
 *
 * <p>The port simulates every projectile's flight client-side: starting from the entity's position
 * and velocity, it steps the motion forward with gravity and drag, stopping at blocks (raycast per
 * step, bounded by {@code simulation-steps}). If no simulated point comes within {@code
 * distance-check} of your feet or head, nothing happens; otherwise it shuffles the eight
 * horizontal directions, picks the first whose dodge keeps every simulated point outside the
 * check distance while the landing cell stays open (and grounded, with {@code ground-check}), and
 * sets your motion along it.
 *
 * <p>Known gaps against Meteor 1:1: the projectile simulator is a simpler step model, so
 * trajectories differ by a block or two on long shots; {@code ignore-own} can't work because
 * projectile owners aren't in the entity snapshot (docs/meteor/PATCHES.md, P-30); Packet move mode
 * needs the position-packet hook (P-26) and falls back to the velocity mode; and armor-aware
 * danger weighting (P-25) is not applied.
 */
public final class ArrowDodge extends MeteorModule {

    private enum MoveType {
        /** Pushes your motion (Meteor's Velocity). */
        Velocity,
        /** Packet dodge; falls back to Velocity until hook P-26 lands. */
        Packet
    }

    /** Vanilla-style arrow step: drag on all axes, then gravity. */
    private static final double DRAG = 0.99;

    private static final double GRAVITY = 0.05;
    private static final int STEP_LIMIT = 500;

    private final ChoiceSetting<MoveType> moveType = settings()
            .choice("move-type", "Move type", MoveType.values(), MoveType.Velocity, type -> switch (type) {
                case Velocity -> "Velocity";
                case Packet -> "Packet";
            });
    private final FloatSetting moveSpeed = settings().decimal("move-speed", "Move speed", 0.01f, 5, 0.01f, 1);
    private final FloatSetting distanceCheck =
            settings().decimal("distance-check", "Distance check", 0.01f, 5, 0.01f, 1);
    private final BooleanSetting groundCheck = settings().bool("ground-check", "Ground check", true);
    private final BooleanSetting allProjectiles = settings().bool("all-projectiles", "All projectiles", false);
    private final BooleanSetting ignoreOwn = settings()
            .bool("ignore-own", "Ignore own", true)
            .describedAs("Needs the projectile-owner read (P-30); see shouldSkipOwner.");
    private final IntSetting simulationSteps = settings().integer("simulation-steps", "Simulation steps", 0, 5000, 500);

    private final List<double[]> points = new ArrayList<>();

    public ArrowDodge() {
        super("arrow-dodge", "Arrow Dodge", "Tries to dodge arrows coming at you.", MeteorCategory.COMBAT);
        tickEveryTick();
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

        points.clear();
        int steps = simulationSteps.get() <= 0 ? STEP_LIMIT : Math.min(simulationSteps.get(), 5000);
        for (EntityView entity : game.entities()) {
            if (entity.dead() || !entity.isProjectile()) {
                continue;
            }
            if (!allProjectiles.get()
                    && !entity.type().endsWith("_arrow")
                    && !entity.type().endsWith("_trident")) {
                continue;
            }
            if (ignoreOwn.get() && shouldSkipOwner(entity, self)) {
                continue;
            }
            simulate(world, entity, steps);
        }
        if (points.isEmpty()) {
            return;
        }

        double feetY = self.y();
        double headY = self.y() + 1;
        boolean threatened = false;
        for (double[] point : points) {
            double dFeet = Utils.distanceSquared(point[0], point[1], point[2], self.x(), feetY, self.z());
            double dHead = Utils.distanceSquared(point[0], point[1], point[2], self.x(), headY, self.z());
            if (dFeet < square(distanceCheck.get()) || dHead < square(distanceCheck.get())) {
                threatened = true;
                break;
            }
        }
        if (!threatened) {
            return;
        }
        dodge(self, world);
    }

    /**
     * Owner check standing in for the missing owner read (P-30): a projectile that spawned inside
     * your own box moving away is almost certainly yours.
     */
    private static boolean shouldSkipOwner(EntityView projectile, SelfView self) {
        double dx = projectile.x() - self.x();
        double dy = projectile.y() - self.y();
        double dz = projectile.z() - self.z();
        if (dx * dx + dy * dy + dz * dz > 1.0) {
            return false;
        }
        return projectile.velX() * dx + projectile.velY() * dy + projectile.velZ() * dz > 0;
    }

    /** Steps one projectile's flight into {@link #points}, stopping at the first solid block. */
    private void simulate(WorldView world, EntityView entity, int steps) {
        double px = entity.x();
        double py = entity.y();
        double pz = entity.z();
        double vx = entity.velX();
        double vy = entity.velY();
        double vz = entity.velZ();
        for (int i = 0; i < steps; i++) {
            points.add(new double[] {px, py, pz});
            vx *= DRAG;
            vy = vy * DRAG - GRAVITY;
            vz *= DRAG;
            double nx = px + vx;
            double ny = py + vy;
            double nz = pz + vz;
            meteorport.game.HitView hit = world.raycast(
                    px,
                    py,
                    pz,
                    nx - px,
                    ny - py,
                    nz - pz,
                    Math.sqrt(square(nx - px) + square(ny - py) + square(nz - pz)));
            if ("block".equals(hit.kind())) {
                return;
            }
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    /** Shuffles the eight horizontal directions and applies the first safe one. */
    private void dodge(SelfView self, WorldView world) {
        double speed = moveSpeed.get();
        int[][] directions = {{1, 1}, {0, 1}, {-1, 1}, {1, 0}, {-1, 0}, {1, -1}, {0, -1}, {-1, -1}};
        // A Fisher-Yates shuffle over indices keeps the dodge unpredictable without allocations.
        int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        for (int i = order.length - 1; i > 0; i--) {
            int j = Utils.RANDOM.nextInt(i + 1);
            int tmp = order[i];
            order[i] = order[j];
            order[j] = tmp;
        }
        for (int index : order) {
            double vx = directions[index][0] * speed;
            double vz = directions[index][1] * speed;
            if (validDodge(self, world, vx, vz)) {
                if (moveType.get() == MoveType.Packet) {
                    // Fabricated move packets need hook P-26; until then, dodge through velocity.
                }
                self.setVel(vx, 0, vz);
                return;
            }
        }
    }

    /** The dodge target must be free of simulated points, open above, and grounded if asked. */
    private boolean validDodge(SelfView self, WorldView world, double vx, double vz) {
        double nx = self.x() + vx;
        double ny = self.y();
        double nz = self.z() + vz;
        double headY = ny + 1;
        for (double[] point : points) {
            if (Utils.distanceSquared(point[0], point[1], point[2], nx, ny, nz) < square(distanceCheck.get())
                    || Utils.distanceSquared(point[0], point[1], point[2], nx, headY, nz)
                            < square(distanceCheck.get())) {
                return false;
            }
        }
        int bx = (int) Math.floor(nx);
        int by = (int) Math.floor(ny);
        int bz = (int) Math.floor(nz);
        if (world.block(bx, by, bz).isSolid() || world.block(bx, by + 1, bz).isSolid()) {
            return false;
        }
        return !groundCheck.get() || world.block(bx, by - 1, bz).isSolid();
    }

    private static double square(double value) {
        return value * value;
    }
}
