package meteorport.features.veinminer;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Vein Miner: mines a whole vein of the block you start breaking.
 *
 * <p>The port watches your crosshair block: when its type matches the chosen family (stone
 * family, dirt family, or whatever you're aiming at), it flood-fills the neighbours of the same
 * id up to the depth setting, then works the found blocks nearest first with a PRIORITY_HIGH
 * rotation and a swing, and draws them on the world canvas.
 *
 * <p>Known gaps against Meteor 1:1: the trigger and the mining. Meteor starts the vein from the
 * real StartBreakingBlock event and mines each block through the game's break sequence; the
 * port picks the seed from the crosshair and marks the targets, and the destroy packets need the
 * mining-control hook (docs/meteor/PATCHES.md, P-41, Meteor's
 * {@code ClientPlayerInteractionManagerMixin}). The block list becomes the family choice.
 */
public final class VeinMiner extends MeteorModule {

    private enum Family {
        Stone("Stone family", "minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate", "minecraft:andesite"),
        Dirt("Dirt family", "minecraft:dirt", "minecraft:grass_block", "minecraft:coarse_dirt", "minecraft:gravel"),
        Aimed("Whatever you aim at", "", "", "", "");

        private final String label;
        private final String a;
        private final String b;
        private final String c;
        private final String d;

        Family(String label, String a, String b, String c, String d) {
            this.label = label;
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
        }
    }

    private final ChoiceSetting<Family> family =
            settings().choice("blocks", "Blocks", Family.values(), Family.Stone, value -> value.label);
    private final IntSetting depth =
            settings().integer("depth", "Depth", 1, 15, 3).describedAs("How many flood-fill iterations find the vein.");
    private final IntSetting delay = settings().integer("delay", "Delay (ticks)", 0, 20, 0);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting render = settings().bool("render", "Render", true);

    private static final int MAX_VEIN = 128;
    private final int[] veinX = new int[MAX_VEIN];
    private final int[] veinY = new int[MAX_VEIN];
    private final int[] veinZ = new int[MAX_VEIN];
    private final String[] veinId = new String[MAX_VEIN];
    private int veinSize;
    private int timer;
    private boolean seedReady;
    private int seedX;
    private int seedY;
    private int seedZ;
    private String seedId = "";
    private int cursor;

    public VeinMiner() {
        super("veinminer", "Vein Miner", "Mines all nearby blocks of the same type.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
        on(Events.BLOCK_BREAK, break_ -> {
            seedX = break_.x();
            seedY = break_.y();
            seedZ = break_.z();
            seedId = break_.blockName();
            seedReady = true;
        });
    }

    @Override
    protected void onEnable() {
        veinSize = 0;
        cursor = 0;
        timer = 0;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (!render.get()) {
            return;
        }
        for (int i = 0; i < veinSize; i++) {
            RenderUtils.box(
                    canvas,
                    veinX[i],
                    veinY[i],
                    veinZ[i],
                    veinX[i] + 1,
                    veinY[i] + 1,
                    veinZ[i] + 1,
                    RenderUtils.withAlpha(0xCC0000, 10),
                    RenderUtils.withAlpha(0xCC0000, 255));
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

        if (veinSize > 0) {
            workVein(world, self);
            return;
        }
        if (timer > 0) {
            timer--;
            return;
        }

        // The vein seeds from a block you actually break (Meteor triggers on the
        // start-breaking click), not from whatever the crosshair rests on.
        if (!seedReady) {
            return;
        }
        seedReady = false;
        if (!familyMatches(seedId)) {
            return;
        }
        floodFill(world, seedX, seedY, seedZ, seedId, depth.get());
    }

    private boolean familyMatches(String id) {
        Family chosen = family.get();
        if (chosen == Family.Aimed) {
            return true;
        }
        return id.equals(chosen.a) || id.equals(chosen.b) || id.equals(chosen.c) || id.equals(chosen.d);
    }

    /** Flood-fills same-id neighbours into the vein buffer, breadth first, depth limited. */
    private void floodFill(WorldView world, int x, int y, int z, String id, int depth) {
        veinSize = 0;
        cursor = 0;
        add(x, y, z, id);
        for (int layer = 0; layer < depth && veinSize < MAX_VEIN; layer++) {
            int layerStart = veinSize;
            for (int i = cursor; i < layerStart; i++) {
                int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
                for (int[] dir : dirs) {
                    int nx = veinX[i] + dir[0];
                    int ny = veinY[i] + dir[1];
                    int nz = veinZ[i] + dir[2];
                    if (veinSize < MAX_VEIN && world.block(nx, ny, nz).id().equals(veinId[i])) {
                        add(nx, ny, nz, veinId[i]);
                    }
                }
            }
            if (layerStart == veinSize) {
                break;
            }
            cursor = layerStart;
        }
    }

    private void add(int x, int y, int z, String id) {
        for (int i = 0; i < veinSize; i++) {
            if (veinX[i] == x && veinY[i] == y && veinZ[i] == z) {
                return;
            }
        }
        if (veinSize >= MAX_VEIN) {
            return;
        }
        veinX[veinSize] = x;
        veinY[veinSize] = y;
        veinZ[veinSize] = z;
        veinId[veinSize] = id;
        veinSize++;
        timer = delay.get();
    }

    private void workVein(WorldView world, SelfView self) {
        while (cursor < veinSize
                && world.block(veinX[cursor], veinY[cursor], veinZ[cursor]).isAir()) {
            cursor++;
        }
        if (cursor >= veinSize) {
            veinSize = 0;
            return;
        }
        int x = veinX[cursor];
        int y = veinY[cursor];
        int z = veinZ[cursor];
        if (Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5) > 36.0) {
            return;
        }
        if (rotate.get()) {
            Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), x + 0.5, y + 0.5, z + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        }
        self.swingHand(false);
    }
}
