package meteorport.features.nuker;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.BlockMiner;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Nuker: breaks every block around you.
 *
 * <p>The port scans the chosen shape (sphere, uniform cube) around the player on the tick into a
 * reusable bounded candidate list, sorts it (closest, furthest, top down), and works up to the
 * per-tick cap: a PRIORITY_HIGH rotation plus a swing for each target, with the best one boxed on
 * the world canvas. Flatten mode stays above the floor line; Smash mode takes only
 * instant-breakables (hardness 0). The delay paces the batches.
 *
 * <p>Each batch is broken with destroy packets ({@link BlockMiner}).
 *
 * <p>Known gaps against Meteor 1:1: no packet or interact mode choice, and the mode filters stand
 * in for the block list.
 */
public final class Nuker extends MeteorModule {

    private enum Shape {
        Sphere,
        UniformCube
    }

    private enum Mode {
        All,
        Flatten,
        Smash
    }

    private enum SortMode {
        Closest,
        Furthest,
        TopDown
    }

    private static final int MAX_TARGETS = 64;

    private final ChoiceSetting<Shape> shape =
            settings().choice("shape", "Shape", Shape.values(), Shape.Sphere, value -> value.name());
    private final ChoiceSetting<Mode> mode =
            settings().choice("mode", "Mode", Mode.values(), Mode.Flatten, value -> value.name());
    private final FloatSetting range = settings().decimal("range", "Range", 0, 6, 0.1f, 4);
    private final IntSetting delay = settings().integer("delay", "Delay (ticks)", 0, 20, 0);
    private final IntSetting maxPerTick = settings()
            .integer("max-blocks-per-tick", "Max per tick", 1, 8, 1)
            .describedAs("How many targets one batch marks and swings at.");
    private final ChoiceSetting<SortMode> sortMode =
            settings().choice("sort-mode", "Sort mode", SortMode.values(), SortMode.Closest, value -> value.name());
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting swing = settings().bool("swing", "Swing", true);
    private final BooleanSetting render = settings().bool("render", "Render target", true);

    // The reusable scan result, best candidate first, bounded at MAX_TARGETS.
    private final int[] targetXs = new int[MAX_TARGETS];
    private final int[] targetYs = new int[MAX_TARGETS];
    private final int[] targetZs = new int[MAX_TARGETS];
    private final double[] scores = new double[MAX_TARGETS];
    private int targetCount;

    private int timer;
    private final BlockMiner miner = new BlockMiner();

    public Nuker() {
        super("nuker", "Nuker", "Breaks every block around you.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        timer = 0;
        miner.reset();
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (render.get() && targetCount > 0) {
            RenderUtils.box(
                    canvas,
                    targetXs[0],
                    targetYs[0],
                    targetZs[0],
                    targetXs[0] + 1,
                    targetYs[0] + 1,
                    targetZs[0] + 1,
                    RenderUtils.withAlpha(0xFF0000, 50),
                    RenderUtils.withAlpha(0xFF0000, 255));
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
        miner.tick(world);
        if (timer > 0) {
            timer--;
            return;
        }
        timer = delay.get();

        scan(world, self);
        int sent = 0;
        for (int i = 0; i < targetCount && sent < maxPerTick.get(); i++) {
            BlockStateView block = world.block(targetXs[i], targetYs[i], targetZs[i]);
            if (!miner.mine(game, self, block, targetXs[i], targetYs[i], targetZs[i])) {
                continue;
            }
            sent++;
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(), self.eyeY(), self.z(), targetXs[i] + 0.5, targetYs[i] + 0.5, targetZs[i] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
            }
            if (swing.get()) {
                self.swingHand(false);
            }
        }
    }

    /** Fills the candidate list, best target first, from the shape around the player. */
    private void scan(WorldView world, SelfView self) {
        targetCount = 0;
        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        int r = shape.get() == Shape.UniformCube ? Math.round(range.get()) : (int) Math.ceil(range.get());

        for (int dy = r; dy >= -r; dy--) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = px + dx;
                    int y = py + dy;
                    int z = pz + dz;
                    if (shape.get() == Shape.Sphere
                            && Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5)
                                    > (double) range.get() * range.get()) {
                        continue;
                    }
                    if (shape.get() == Shape.UniformCube
                            && Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.abs(dz)) >= r) {
                        continue;
                    }
                    if (mode.get() == Mode.Flatten && y < py) {
                        continue;
                    }
                    BlockStateView block = world.block(x, y, z);
                    if (block.isAir() || block.isLiquid() || block.hardness() < 0) {
                        continue;
                    }
                    if (mode.get() == Mode.Smash && block.hardness() > 0) {
                        continue;
                    }
                    double score =
                            switch (sortMode.get()) {
                                case Closest ->
                                    -Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5);
                                case Furthest ->
                                    Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5);
                                case TopDown -> y;
                            };
                    insert(x, y, z, score);
                }
            }
        }
    }

    /** Keeps the list sorted best-first, bounded at {@link #MAX_TARGETS}. */
    private void insert(int x, int y, int z, double score) {
        if (targetCount >= MAX_TARGETS) {
            // Full: a candidate only enters if it beats the current worst.
            if (score <= scores[targetCount - 1]) {
                return;
            }
            targetCount--;
        }
        int position = targetCount;
        while (position > 0 && score > scores[position - 1]) {
            targetXs[position] = targetXs[position - 1];
            targetYs[position] = targetYs[position - 1];
            targetZs[position] = targetZs[position - 1];
            scores[position] = scores[position - 1];
            position--;
        }
        targetXs[position] = x;
        targetYs[position] = y;
        targetZs[position] = z;
        scores[position] = score;
        targetCount++;
    }
}
