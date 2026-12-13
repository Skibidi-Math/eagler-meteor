package meteorport.features.liquidfiller;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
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
import meteorport.util.Utils;

/**
 * Liquid Filler: fills liquid source blocks with the chosen material.
 *
 * <p>The port scans the sphere around the player on the tick into a reusable
 * bounded list, picks the furthest first (Meteor's default sort so you fill toward the far end),
 * selects the material from the hotbar, turns with a PRIORITY_HIGH rotation, and places through
 * {@code self().useBlock} against the support below or beside the liquid, up to the per-tick cap.
 * A box marks the cell being filled; the delay paces batches.
 *
 * <p>Known gaps against Meteor 1:1: the fluid state read stops at {@code isLiquid()}, so flowing
 * liquid counts as a source and gets filled too (harmless in vanilla, one extra block spent); the
 * block whitelist becomes the material choice; light-level style checks don't apply here.
 */
public final class LiquidFiller extends MeteorModule {

    private enum PlaceIn {
        Both,
        Water,
        Lava
    }

    private enum Material {
        Dirt("minecraft:dirt"),
        Cobblestone("minecraft:cobblestone"),
        Stone("minecraft:stone"),
        Netherrack("minecraft:netherrack"),
        Granite("minecraft:granite");

        private final String itemId;

        Material(String itemId) {
            this.itemId = itemId;
        }
    }

    private static final int MAX_CELLS = 64;

    private final ChoiceSetting<PlaceIn> placeIn =
            settings().choice("place-in", "Place in", PlaceIn.values(), PlaceIn.Both, PlaceIn::name);
    private final ChoiceSetting<Material> material =
            settings().choice("material", "Material", Material.values(), Material.Dirt, Material::name);
    private final IntSetting placeRange = settings().integer("place-range", "Place range", 1, 6, 5);
    private final IntSetting delay = settings().integer("delay", "Delay (ticks)", 0, 20, 0);
    private final IntSetting maxPerTick = settings()
            .integer("max-blocks-per-tick", "Max per tick", 1, 10, 1)
            .describedAs("How many cells one batch fills.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    // The reusable scan result, furthest cell first, bounded at MAX_CELLS.
    private final int[] cellX = new int[MAX_CELLS];
    private final int[] cellY = new int[MAX_CELLS];
    private final int[] cellZ = new int[MAX_CELLS];
    private final double[] cellDistance = new double[MAX_CELLS];
    private int cellCount;

    private int timer;

    public LiquidFiller() {
        super("liquidfiller", "Liquid Filler", "Fills liquid source blocks within range.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        timer = 0;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (cellCount > 0) {
            RenderUtils.box(
                    canvas,
                    cellX[0],
                    cellY[0],
                    cellZ[0],
                    cellX[0] + 1,
                    cellY[0] + 1,
                    cellZ[0] + 1,
                    RenderUtils.withAlpha(0x2266CC, 50),
                    RenderUtils.withAlpha(0x2266CC, 255));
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
        if (timer < delay.get()) {
            timer++;
            return;
        }
        timer = 0;

        int slot = InvUtils.findHotbar(self, material.get().itemId);
        if (slot < 0) {
            return;
        }

        scan(world, self);
        int work = Math.min(cellCount, maxPerTick.get());
        InvUtils.select(self, slot);
        for (int i = 0; i < work; i++) {
            if (rotate.get()) {
                Rotations.Rotation aim =
                        Rotations.to(self.x(), self.eyeY(), self.z(), cellX[i] + 0.5, cellY[i], cellZ[i] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
            }
            placeAt(self, world, cellX[i], cellY[i], cellZ[i]);
        }
    }

    /** Fills the candidate list, furthest cell first, from the sphere around the player. */
    private void scan(WorldView world, SelfView self) {
        cellCount = 0;
        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        int range = placeRange.get();
        for (int dy = -range; dy <= range; dy++) {
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    if (dx * dx + dy * dy + dz * dz > (double) range * range) {
                        continue;
                    }
                    int x = px + dx;
                    int y = py + dy;
                    int z = pz + dz;
                    if (isWantedLiquid(world.block(x, y, z))) {
                        insert(x, y, z, Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5));
                    }
                }
            }
        }
    }

    /** Keeps the list sorted furthest-first, bounded at {@link #MAX_CELLS}. */
    private void insert(int x, int y, int z, double distance) {
        if (cellCount >= MAX_CELLS) {
            // Full: only a candidate further than the nearest kept one can push it out.
            if (distance <= cellDistance[cellCount - 1]) {
                return;
            }
            cellCount--;
        }
        int position = cellCount;
        while (position > 0 && distance > cellDistance[position - 1]) {
            cellX[position] = cellX[position - 1];
            cellY[position] = cellY[position - 1];
            cellZ[position] = cellZ[position - 1];
            cellDistance[position] = cellDistance[position - 1];
            position--;
        }
        cellX[position] = x;
        cellY[position] = y;
        cellZ[position] = z;
        cellDistance[position] = distance;
        cellCount++;
    }

    private boolean isWantedLiquid(BlockStateView cell) {
        if (!cell.isLiquid()) {
            return false;
        }
        boolean water = cell.id().contains("water");
        return switch (placeIn.get()) {
            case Both -> true;
            case Water -> water;
            case Lava -> !water;
        };
    }

    /** Places into the liquid cell by using whichever neighbour is solid enough to click. */
    private void placeAt(SelfView self, WorldView world, int x, int y, int z) {
        // Each entry: the support block to click, and the face of it that touches the cell.
        int[] supportX = {x, x + 1, x - 1, x, x};
        int[] supportY = {y - 1, y, y, y, y};
        int[] supportZ = {z, z, z, z + 1, z - 1};
        String[] supportFace = {"up", "west", "east", "north", "south"};
        for (int i = 0; i < supportFace.length; i++) {
            BlockStateView support = world.block(supportX[i], supportY[i], supportZ[i]);
            if (!support.isAir() && !support.isLiquid()) {
                self.useBlock(supportX[i], supportY[i], supportZ[i], supportFace[i], false);
                self.swingHand(false);
                return;
            }
        }
    }
}
