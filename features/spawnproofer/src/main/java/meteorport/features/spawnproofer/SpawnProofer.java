package meteorport.features.spawnproofer;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * Spawn Proofer: spawn proofs the unlit areas around you.
 *
 * <p>The port scans the range for spawnable cells (air over a full solid floor, standing room
 * of two air blocks), picks a torch or slab from the hotbar, turns toward the cell with a
 * PRIORITY_HIGH rotation, and places through {@code self().useBlock} on the floor's up face.
 * A box marks the cell being proofed; the delay paces placements.
 *
 * <p>Known gaps against Meteor 1:1: the light level. Meteor reads the block's sky and block
 * light and skips anything already bright enough; the port has no light read, so it proofings
 * every candidate cell it meets (wasteful but correct in direction), and the light-level
 * setting stays dormant until the world light hook lands (docs/meteor/PATCHES.md, P-33; Meteor
 * reads {@code Level.getBrightness} through its world accessors). The block list becomes the
 * torch-first choice below.
 */
public final class SpawnProofer extends MeteorModule {

    private final IntSetting placeDelay = settings().integer("place-delay", "Place delay (ticks)", 0, 10, 1);
    private final IntSetting placeRange = settings().integer("place-range", "Place range", 1, 6, 4);
    private final BooleanSetting preferTorches = settings()
            .bool("prefer-torches", "Prefer torches", true)
            .describedAs("Uses a torch when the hotbar has one, else any slab id it finds.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting render = settings().bool("render", "Render target", true);

    private int timer;
    private int proofX;
    private int proofY;
    private int proofZ;
    private boolean hasTarget;

    public SpawnProofer() {
        super("spawnproofer", "Spawn Proofer", "Automatically spawn proofs unlit areas.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        timer = 0;
        hasTarget = false;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (render.get() && hasTarget) {
            RenderUtils.box(
                    canvas,
                    proofX,
                    proofY,
                    proofZ,
                    proofX + 1,
                    proofY + 1,
                    proofZ + 1,
                    RenderUtils.withAlpha(0xFFDD00, 50),
                    RenderUtils.withAlpha(0xFFDD00, 255));
        }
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
        if (timer < placeDelay.get()) {
            timer++;
            return;
        }
        timer = 0;

        int slot = findProofBlock(self);
        if (slot < 0) {
            return;
        }

        hasTarget = false;
        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        int range = placeRange.get();
        for (int dy = 0; dy <= 2 && !hasTarget; dy++) {
            for (int dx = -range; dx <= range && !hasTarget; dx++) {
                for (int dz = -range; dz <= range && !hasTarget; dz++) {
                    int x = px + dx;
                    int y = py + dy;
                    int z = pz + dz;
                    if (isSpawnable(world, x, y, z)) {
                        proofX = x;
                        proofY = y;
                        proofZ = z;
                        hasTarget = true;
                    }
                }
            }
        }
        if (!hasTarget) {
            return;
        }

        InvUtils.select(self, slot);
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), proofX + 0.5, proofY - 1, proofZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        }
        self.useBlock(proofX, proofY - 1, proofZ, "up", false);
        self.swingHand(false);
    }

    /** A cell counts when it and the cell above are air and the floor is a full solid block. */
    private boolean isSpawnable(WorldView world, int x, int y, int z) {
        BlockStateView floor = world.block(x, y - 1, z);
        return world.block(x, y, z).isAir() && world.block(x, y + 1, z).isAir() && floor.isFullCube();
    }

    private int findProofBlock(SelfView self) {
        int torch = -1;
        int other = -1;
        for (int i = 0; i < 9; i++) {
            String id = self.slot(i).itemId();
            if (id.equals("minecraft:torch")) {
                torch = i;
            } else if (other < 0 && (id.endsWith("_slab") || id.equals("minecraft:stone_button"))) {
                other = i;
            }
        }
        if (preferTorches.get() && torch >= 0) {
            return torch;
        }
        return torch >= 0 ? torch : other;
    }
}
