package meteorport.features.autoanvil;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Auto Anvil: drops anvils on a player to grind their helmet away, Meteor's Auto Anvil.
 *
 * <p>The port picks the nearest player in range and, on the delay, places anvils from the hotbar
 * into the cells above the target's head, from the configured height downwards, skipping cells
 * their body already occupies. With {@code place-at-feet} it also drops a button or pressure plate
 * into the target's feet cell so the anvils break as they land.
 *
 * <p>Known gaps against Meteor 1:1: {@code toggle-on-break} (stop when the target's helmet slot
 * empties) needs the entity armor read (docs/meteor/PATCHES.md, P-25) and is off; the anvil
 * screen isn't cancelled (no screen-open hook), and the buttons/plates go through the facade's
 * useBlock, so they need a solid neighbour like any placement.
 */
public final class AutoAnvil extends MeteorModule {

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 5, 0.1f, 4);
    private final IntSetting height =
            settings().integer("height", "Height", 0, 5, 2).describedAs("How far above the target to place anvils.");
    private final IntSetting delay = settings().integer("delay", "Delay (ticks)", 0, 50, 10);
    private final BooleanSetting placeButton = settings()
            .bool("place-at-feet", "Place at feet", true)
            .describedAs("Drops a button or pressure plate at the target's feet to break the anvils.");
    private final BooleanSetting multiPlace = settings().bool("multi-place", "Multi place", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private int timer;

    public AutoAnvil() {
        super(
                "auto-anvil",
                "Auto Anvil",
                "Automatically places anvils above players to destroy helmets.",
                MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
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
        EntityView target = firstTarget(game);
        if (target == null) {
            return;
        }

        int tx = (int) Math.floor(target.x());
        int ty = (int) Math.floor(target.y());
        int tz = (int) Math.floor(target.z());

        if (placeButton.get()) {
            place(self, world, tx, ty, tz, itemId(self, buttonOrPlate(self)), rotate.get());
        }

        int anvilSlot = findSuffix(self, "_anvil");
        if (anvilSlot < 0) {
            return;
        }
        if (timer++ < delay.get()) {
            return;
        }
        timer = 0;

        for (int i = height.get(); i > 1; i--) {
            int y = ty + 1 + i;
            if (y >= world.buildHeight() || !world.block(tx, y, tz).isReplaceable()) {
                continue;
            }
            // The column between the target's head and the cell must be clear enough to drop through.
            boolean blocked = false;
            for (int j = 1; j <= i; j++) {
                if (!world.block(tx, ty + j, tz).isReplaceable()) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                continue;
            }
            if (place(self, world, tx, y, tz, itemId(self, anvilSlot), rotate.get()) && !multiPlace.get()) {
                break;
            }
        }
    }

    private EntityView firstTarget(MeteorGame game) {
        for (EntityView entity : EntityUtils.targets(
                game, targetRange.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))) {
            return entity;
        }
        return null;
    }

    /** A hotbar slot holding a button or pressure plate, or -1. */
    private static int buttonOrPlate(SelfView self) {
        for (int i = 0; i < 9; i++) {
            String item = self.slot(i).itemId();
            if (item.endsWith("_button") || item.endsWith("_pressure_plate")) {
                return i;
            }
        }
        return -1;
    }

    private static int findSuffix(SelfView self, String suffix) {
        for (int i = 0; i < 9; i++) {
            if (self.slot(i).itemId().endsWith(suffix)) {
                return i;
            }
        }
        return -1;
    }

    private static String itemId(SelfView self, int slot) {
        return slot < 0 ? "" : self.slot(slot).itemId();
    }

    /** Selects the item, rotates, and clicks the cell against its solid neighbour. */
    private boolean place(SelfView self, WorldView world, int x, int y, int z, String itemId, boolean rotate) {
        if (itemId.isEmpty() || !world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return false;
        }
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, itemId) < 0) {
                return false;
            }
            if (rotate) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(),
                        self.eyeY(),
                        self.z(),
                        candidates[i][0] + 0.5,
                        candidates[i][1] + 0.5,
                        candidates[i][2] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            boolean placed = self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return placed;
        }
        return false;
    }
}
