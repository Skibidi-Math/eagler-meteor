package meteorport.features.scaffold;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Scaffold: automatically places blocks under you, Meteor's way.
 *
 * <p>While you walk (or click, with {@code only-on-click}), the module bridges the gap beneath
 * your feet: it picks the cell under you - one lower while you sneak and don't jump - finds the
 * solid neighbour to click against, turns your server-side rotations onto that face at high
 * priority, and places the held block there. Auto-switch looks through the hotbar for a common
 * scaffold block; fast tower lifts you by the tower speed whenever you hold jump with headroom.
 *
 * <p>Known gaps against Meteor 1:1: the block whitelist becomes the built-in block list (no list
 * settings yet), air place, radius, ahead-of-edge scanning, multi-block placement and the target
 * render are not ported, and the anticheat story is best-effort - rotations are queued but the
 * placement order and timing Meteor tunes are simplified. Freecam and driving checks don't exist
 * here.
 */
public final class Scaffold extends MeteorModule {

    /** Common scaffold blocks, the stand-in for Meteor's block list. */
    private static final String[] PLACEABLE = {
        "minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:stone", "minecraft:dirt",
        "minecraft:netherrack", "minecraft:end_stone", "minecraft:obsidian", "minecraft:oak_planks",
        "minecraft:sandstone", "minecraft:white_wool"
    };

    private final BooleanSetting autoSwitch = settings()
            .bool("auto-switch", "Auto switch", true)
            .describedAs("Swaps to a block from the built-in list before placing.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Rotates toward the blocks being placed.");
    private final BooleanSetting fastTower = settings()
            .bool("fast-tower", "Fast tower", false)
            .describedAs("Towers upwards faster while you hold jump.");
    private final FloatSetting towerSpeed = settings()
            .decimal("tower-speed", "Tower speed", 0, 1, 0.05f, 0.5f)
            .describedAs("The speed at which to tower.");
    private final BooleanSetting onlyOnClick = settings()
            .bool("only-on-click", "Only on click", false)
            .describedAs("Places one block per right click instead of continuously.");
    private final FloatSetting aheadDistance = settings()
            .decimal("ahead-distance", "Ahead distance", 0, 1, 0.1f, 0)
            .describedAs("How far ahead of you to place.");

    private boolean sneakHeld;
    private boolean jumpHeld;

    public Scaffold() {
        super("scaffold", "Scaffold", "Automatically places blocks under you.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
        on(Events.CLICK, this::onClick);
    }

    private void onMovementInput(MovementInput input) {
        sneakHeld = input.sneak();
        jumpHeld = input.jump();
    }

    private void onClick(int button) {
        if (onlyOnClick.get() && button == ClickListener.RIGHT) {
            place(meteor());
        }
    }

    @Override
    protected void onTick() {
        if (!onlyOnClick.get()) {
            place(meteor());
        }
    }

    private void onMove(PlayerMove move) {
        if (!fastTower.get() || !jumpHeld || sneakHeld) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            return;
        }
        // Meteor boosts through the jump's ascend; the ground step is vanilla physics.
        if (move.y() <= 0.0) {
            return;
        }
        int headY = (int) Math.floor(self.y()) + 2;
        if (world.block((int) Math.floor(self.x()), headY, (int) Math.floor(self.z()))
                .isSolid()) {
            return;
        }
        if (move.y() < towerSpeed.get()) {
            move.setY(towerSpeed.get());
        }
    }

    private void place(MeteorGame game) {
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }

        int bx = (int) Math.floor(self.x());
        int by = (int) Math.floor(self.y()) - 1;
        int bz = (int) Math.floor(self.z());
        if (aheadDistance.get() > 0) {
            double yaw = Math.toRadians(self.yaw());
            bx += (int) Math.round(-Math.sin(yaw) * aheadDistance.get());
            bz += (int) Math.round(Math.cos(yaw) * aheadDistance.get());
        }
        // Sneak walks the bridge one lower ("same y, sneak off"); never above your feet.
        if (sneakHeld && !jumpHeld) {
            by -= 1;
        }
        if (by >= (int) Math.floor(self.y())) {
            by = (int) Math.floor(self.y()) - 1;
        }
        if (!world.block(bx, by, bz).isReplaceable()) {
            return;
        }

        int[] neighbor = placeNeighbor(world, bx, by, bz);
        if (neighbor == null) {
            return;
        }
        int nx = neighbor[0];
        int ny = neighbor[1];
        int nz = neighbor[2];
        String face = neighbor[3] == 0
                ? "up"
                : neighbor[3] == 1 ? "south" : neighbor[3] == 2 ? "north" : neighbor[3] == 3 ? "east" : "west";

        if (autoSwitch.get() && !holdingPlaceable(self)) {
            int slot = findPlaceable(self);
            if (slot >= 0) {
                InvUtils.select(self, slot);
            }
        }
        if (rotate.get()) {
            Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), nx + 0.5, ny + 0.5, nz + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
        }
        self.useBlock(nx, ny, nz, face, false);
    }

    /** Finds the solid neighbour of a cell: below first, then the four sides. */
    private int[] placeNeighbor(WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z, 0}, {x, y, z - 1, 1}, {x, y, z + 1, 2}, {x - 1, y, z, 3}, {x + 1, y, z, 4}};
        for (int[] c : candidates) {
            if (world.block(c[0], c[1], c[2]).isSolid()) {
                return c;
            }
        }
        return null;
    }

    private boolean holdingPlaceable(SelfView self) {
        String held = self.heldItemId();
        for (String block : PLACEABLE) {
            if (block.equals(held)) {
                return true;
            }
        }
        return false;
    }

    private int findPlaceable(SelfView self) {
        for (int slot = 0; slot < 9; slot++) {
            String item = self.slot(slot).itemId();
            for (String block : PLACEABLE) {
                if (block.equals(item)) {
                    return slot;
                }
            }
        }
        return -1;
    }
}
