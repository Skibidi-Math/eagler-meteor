package meteorport.features.anchor;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.Utils;

/**
 * Anchor: stops your movement completely over a hole and pulls you in, Meteor's way.
 *
 * <p>When you stand above a hole (bedrock or obsidian walls and floor) and look down past the
 * minimum pitch, the module takes the horizontal motion out of every physics step, sliding you
 * toward the hole's centre, and with {@code pull} on adds a steady downward pull. With {@code
 * cancel-jump-in-hole} it also flattens your upward velocity so you can't hop out.
 *
 * <p>Known gaps against Meteor 1:1: the hole scan checks block ids through the facade (the same
 * bedrock, obsidian and crying obsidian set), so partial shapes count as solid; and the pull speed
 * is applied per second, honouring the setting's description (Meteor applies it per tick).
 */
public final class Anchor extends MeteorModule {

    private static final String[] HOLE_BLOCKS = {"minecraft:bedrock", "minecraft:obsidian", "minecraft:crying_obsidian"
    };

    private final IntSetting maxHeight = settings()
            .integer("max-height", "Max height", 0, 255, 10)
            .describedAs("How far below you Anchor looks for a hole.");
    private final IntSetting minPitch = settings()
            .integer("min-pitch", "Min pitch", -90, 90, 0)
            .describedAs("The minimum pitch at which Anchor works.");
    private final BooleanSetting cancelMove = settings()
            .bool("cancel-jump-in-hole", "Cancel jump in hole", false)
            .describedAs("Prevents you from jumping when Anchor is active and Min Pitch is met.");
    private final BooleanSetting pull =
            settings().bool("pull", "Pull", false).describedAs("Pulls you down toward the hole.");
    private final FloatSetting pullSpeed = settings()
            .decimal("pull-speed", "Pull speed", 0, 5, 0.1f, 0.3f)
            .describedAs("How fast to pull toward the hole, in blocks per second.");

    private boolean wasInHole;
    private boolean foundHole;
    private double holeX;
    private double holeZ;
    /** Flattens the jump for one step when a hole is held. */
    private boolean cancelJumpNow;

    public Anchor() {
        super(
                "anchor",
                "Anchor",
                "Helps you get into holes by stopping your movement over a hole.",
                MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
    }

    @Override
    protected void onEnable() {
        wasInHole = false;
        foundHole = false;
        holeX = 0;
        holeZ = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            foundHole = false;
            cancelJumpNow = false;
            return;
        }

        cancelJumpNow = foundHole && cancelMove.get() && self.pitch() >= minPitch.get();

        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());

        if (isHole(world, x, y, z)) {
            wasInHole = true;
            holeX = x + 0.5;
            holeZ = z + 0.5;
            foundHole = false;
            return;
        }
        if (wasInHole && (int) holeX == x && (int) holeZ == z) {
            return;
        }
        wasInHole = false;

        foundHole = false;
        if (self.pitch() < minPitch.get()) {
            return;
        }

        int scanY = y;
        for (int i = 0; i < maxHeight.get(); i++) {
            scanY--;
            if (!world.isLoaded(x, z) || world.block(x, scanY, z).isSolid()) {
                break;
            }
            if (isHole(world, x, scanY, z)) {
                foundHole = true;
                holeX = x + 0.5;
                holeZ = z + 0.5;
                break;
            }
        }
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null) {
            return;
        }
        if (cancelJumpNow) {
            move.setY(Math.min(move.y(), 0));
        }
        if (!foundHole) {
            return;
        }
        double deltaX = Utils.clamp(holeX - self.x(), -0.05, 0.05);
        double deltaZ = Utils.clamp(holeZ - self.z(), -0.05, 0.05);
        move.setX(deltaX);
        move.setZ(deltaZ);
        if (pull.get()) {
            // Meteor applies pullSpeed per tick (blocks per tick).
            move.setY(move.y() - pullSpeed.get());
        }
    }

    private boolean isHole(WorldView world, int x, int y, int z) {
        return isHoleBlock(world, x, y - 1, z)
                && isHoleBlock(world, x + 1, y, z)
                && isHoleBlock(world, x - 1, y, z)
                && isHoleBlock(world, x, y, z + 1)
                && isHoleBlock(world, x, y, z - 1);
    }

    private boolean isHoleBlock(WorldView world, int x, int y, int z) {
        String id = world.block(x, y, z).id();
        for (String holeBlock : HOLE_BLOCKS) {
            if (id.equals(holeBlock)) {
                return true;
            }
        }
        return false;
    }
}
