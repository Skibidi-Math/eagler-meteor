package meteorport.features.safewalk;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * SafeWalk: prevents you from walking off blocks, Meteor's way.
 *
 * <p>With the sneak option on, the module feels for the edge the way Meteor's sneak mode does:
 * when the box ahead of you - shrunk by the edge distance and extended down a step height - would
 * find no ground, the sneak key is pressed for you, and vanilla mechanics stop you at the edge
 * until you turn back. The minimum fall distance gates it, so shallow curbs stay walkable, and
 * {@code sneak-on-sprint} decides whether sprinting disables the guard.
 *
 * <p>Known gap against Meteor 1:1: Meteor clips the movement inside the engine's collision sweep
 * itself (PATCHES, P-16); the port clips the step in the MOVE event instead - per axis, the step
 * is reduced so the player's box keeps support beneath it - which holds the same edge but can sit
 * a hair inside it. The {@code safe-sneak} fallback still needs that collision hook. The render
 * helpers aren't ported.
 */
public final class SafeWalk extends MeteorModule {

    private static final double HALF_WIDTH = 0.3;
    private static final double STEP_HEIGHT = 0.6;

    private final IntSetting fallDistance = settings()
            .integer("minimum-fall-distance", "Minimum fall distance", 1, 32, 1)
            .describedAs("The minimum number of blocks you are expected to fall before the module activates.");
    private final BooleanSetting sneak =
            settings().bool("sneak", "Sneak", false).describedAs("Sneaks when approaching the edge of a block.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting safeSneak = settings()
            .bool("safe-sneak", "Safe sneak", true)
            .describedAs("Also clips at the ledge when the sneak trigger misses (needs hook P-16).");

    private final BooleanSetting sneakSprint = settings()
            .bool("sneak-on-sprint", "Sneak on sprint", true)
            .describedAs("Sneaks even when sprinting at the block edge.");
    private final FloatSetting edgeDistance = settings()
            .decimal("edge-distance", "Edge distance", 0, 0.3f, 0.01f, 0.3f)
            .describedAs("How close to the edge the sneak kicks in.");

    private boolean sprintHeld;

    public SafeWalk() {
        super("safe-walk", "Safe Walk", "Prevents you from walking off blocks.", MeteorCategory.MOVEMENT);
        on(Events.MOVEMENT, this::onMovementInput);
        on(Events.MOVE, this::onMove);
    }

    /** The plain clip: per axis, keep the step only while the box stays over support. */
    private void onMove(PlayerMove move) {
        if (!move.onGround() || (move.x() == 0 && move.z() == 0)) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null
                || world == null
                || self.dead()
                || !self.onGround()
                || self.touchingWater()
                || self.touchingLava()
                || self.climbing()) {
            return;
        }
        int minFall = fallDistance.get();
        double feetY = self.y();
        if (!supported(world, self.x(), self.z(), feetY, minFall)) {
            return; // already off the ledge (jumped, fell): clamping can't help now
        }
        double dx = move.x();
        double dz = move.z();
        if (supported(world, self.x() + dx, self.z() + dz, feetY, minFall)) {
            return; // the whole step keeps support
        }
        if (supported(world, self.x() + dx, self.z(), feetY, minFall)) {
            move.setZ(0); // cross the edge along x only
        } else if (supported(world, self.x(), self.z() + dz, feetY, minFall)) {
            move.setX(0); // cross along z only
        } else {
            move.setX(0);
            move.setZ(0);
        }
    }

    /** Whether the box at {@code x, z} still has ground no deeper than {@code minFall} below it. */
    private boolean supported(WorldView world, double x, double z, double feetY, int minFall) {
        double half = HALF_WIDTH;
        return groundWithin(world, x, z, feetY, minFall)
                || groundWithin(world, x - half, z - half, feetY, minFall)
                || groundWithin(world, x + half, z - half, feetY, minFall)
                || groundWithin(world, x - half, z + half, feetY, minFall)
                || groundWithin(world, x + half, z + half, feetY, minFall);
    }

    /** Whether any solid block sits within {@code minFall} blocks under this point. */
    private boolean groundWithin(WorldView world, double x, double z, double feetY, int minFall) {
        int baseY = (int) Math.floor(feetY);
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int d = 1; d <= minFall; d++) {
            if (world.block(bx, baseY - d, bz).isSolid()) {
                return true;
            }
        }
        return false;
    }

    private void onMovementInput(MovementInput input) {
        sprintHeld = input.sprint();
        if (!sneak.get()) {
            return; // the plain clip path needs hook P-16 (collision shapes)
        }
        if (input.sneak() || (!input.forward() && !input.backward() && !input.left() && !input.right())) {
            return;
        }
        if (!edgeAhead()) {
            return;
        }
        input.setSneak(true);
    }

    /** Whether the ground ahead of this tick's movement is a real fall, not a curb. */
    private boolean edgeAhead() {
        MeteorGame game = meteor();
        if (game == null) {
            return false;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || !self.onGround()) {
            return false;
        }
        if (!sneakSprint.get() && sprintHeld) {
            return false;
        }
        if (fallDepth(world, self.x(), self.y(), self.z()) < fallDistance.get()) {
            return false;
        }
        double half = HALF_WIDTH - edgeDistance.get();
        return !groundUnder(world, self.x(), self.z(), half, self.y());
    }

    /** Blocks you would fall through: down from your feet until the first solid block. */
    private int fallDepth(WorldView world, double x, double y, double z) {
        int baseY = (int) Math.floor(y);
        for (int depth = 1; depth <= 32; depth++) {
            if (world.block((int) Math.floor(x), baseY - depth, (int) Math.floor(z))
                    .isSolid()) {
                return depth;
            }
        }
        return 32;
    }

    /** Whether any sample point under the shrunken, step-deep box finds ground. */
    private boolean groundUnder(WorldView world, double x, double z, double half, double feetY) {
        int blockY = (int) Math.floor(feetY - STEP_HEIGHT);
        if (half <= 0) {
            return world.block((int) Math.floor(x), blockY, (int) Math.floor(z)).isSolid();
        }
        return solidAt(world, x, z, blockY)
                || solidAt(world, x - half, z - half, blockY)
                || solidAt(world, x + half, z - half, blockY)
                || solidAt(world, x - half, z + half, blockY)
                || solidAt(world, x + half, z + half, blockY);
    }

    private boolean solidAt(WorldView world, double x, double z, int y) {
        return world.block((int) Math.floor(x), y, (int) Math.floor(z)).isSolid();
    }
}
