package meteorport.features.autosurround;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.DamageUtils;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Surround: surrounds you in blast-resistant blocks to blunt crystal damage, Meteor's Surround.
 *
 * <p>The port scans the four side cells of your feet block (plus, with {@code double-height}, the
 * cells above them) and fills every replaceable one with obsidian from the hotbar, clicked against
 * a solid neighbour with server-side rotations. {@code protect} attacks nearby end crystals that
 * threaten an unfilled position while you would survive the blast.
 *
 * <p>Known gaps against Meteor 1:1: the block list is a fixed obsidian family (no list settings),
 * centering is not ported (needs a move-packet hook, P-26), the render group and the
 * module-toggle group are dropped, and block safety classes the render by explosion resistance -
 * the facade exposes hardness instead (docs/meteor/PATCHES.md, P-29). Armor-aware crystal damage
 * for {@code protect} needs the entity armor read (P-25), so raw damage is used.
 */
public final class Surround extends MeteorModule {

    private static final String[] BLOCKS = {
        "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:netherite_block"
    };
    /** Only the sides; up and down are handled by the caller. */
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final IntSetting delay =
            settings().integer("delay", "Delay (ticks)", 0, 20, 0).describedAs("Ticks between block placements.");
    private final IntSetting blocksPerTick = settings().integer("blocks-per-tick", "Blocks per tick", 1, 5, 1);
    private final BooleanSetting doubleHeight = settings()
            .bool("double-height", "Double height", false)
            .describedAs("Also fills the cells above the side blocks (anti face place).");
    private final BooleanSetting onlyOnGround = settings().bool("only-on-ground", "Only on ground", true);
    private final BooleanSetting toggleOnYChange = settings().bool("toggle-on-y-change", "Toggle on Y change", true);
    private final BooleanSetting toggleOnComplete = settings().bool("toggle-on-complete", "Toggle on complete", false);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting protect = settings()
            .bool("protect", "Protect", true)
            .describedAs("Breaks crystals that threaten an unfilled surround position.");

    private int timer;
    private int lastY;
    private boolean placed;

    public Surround() {
        super(
                "surround",
                "Surround",
                "Surrounds you in blocks to prevent massive crystal damage.",
                MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = delay.get();
        placed = false;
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
        if (toggleOnYChange.get() && lastY != 0 && (int) Math.floor(self.y()) != lastY) {
            setEnabled(false);
            info("Toggled off because your Y level changed.");
            return;
        }
        lastY = (int) Math.floor(self.y());
        if (onlyOnGround.get() && !self.onGround()) {
            return;
        }
        if (timer++ < delay.get()) {
            return;
        }
        timer = 0;

        int bx = (int) Math.floor(self.x());
        int by = (int) Math.floor(self.y());
        int bz = (int) Math.floor(self.z());

        int placedCount = 0;
        boolean complete = true;
        int threatX = 0;
        int threatY = 0;
        int threatZ = 0;
        boolean hasThreat = false;

        for (int[] side : SIDES) {
            int x = bx + side[0];
            int z = bz + side[1];
            if (fill(self, world, x, by, z, rotate.get()) && ++placedCount >= blocksPerTick.get()) {
                return;
            }
            if (world.block(x, by, z).isReplaceable()) {
                complete = false;
                if (!hasThreat) {
                    threatX = x;
                    threatY = by;
                    threatZ = z;
                    hasThreat = true;
                }
            } else if (doubleHeight.get()) {
                if (fill(self, world, x, by + 1, z, rotate.get()) && ++placedCount >= blocksPerTick.get()) {
                    return;
                }
                if (world.block(x, by + 1, z).isReplaceable()) {
                    complete = false;
                }
            }
        }

        if (protect.get() && hasThreat) {
            protectCrystals(game, self, world, threatX, threatY, threatZ);
        }
        if (complete && placed && toggleOnComplete.get()) {
            setEnabled(false);
        }
    }

    /** Places a blast-resistant block into one cell, clicked against a solid neighbour. */
    private boolean fill(SelfView self, WorldView world, int x, int y, int z, boolean rotate) {
        if (!world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return false;
        }
        int[] support = supportFace(world, x, y, z);
        if (support == null) {
            return false;
        }
        for (String block : BLOCKS) {
            int slot = InvUtils.findHotbar(self, block);
            if (slot < 0) {
                continue;
            }
            InvUtils.select(self, slot);
            if (rotate) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(), self.eyeY(), self.z(), support[0] + 0.5, support[1] + 0.5, support[2] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
            }
            boolean placedNow = self.useBlock(support[0], support[1], support[2], SUPPORT_FACES[support[3]], false);
            if (placedNow) {
                placed = true;
            }
            return placedNow;
        }
        return false;
    }

    /** Faces a support neighbour may be clicked through, indexed like {@link #supportFace}. */
    static final String[] SUPPORT_FACES = {"up", "south", "north", "east", "west"};

    /** The solid neighbour of a cell and the face to click: x, y, z, index into {@link #SUPPORT_FACES}. */
    static int[] supportFace(WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        for (int i = 0; i < candidates.length; i++) {
            BlockStateView block = world.block(candidates[i][0], candidates[i][1], candidates[i][2]);
            if (block.isSolid() && !block.isReplaceable()) {
                return new int[] {candidates[i][0], candidates[i][1], candidates[i][2], i};
            }
        }
        return null;
    }

    /** Attacks crystals near a threatened position while you would survive the blast. */
    private void protectCrystals(MeteorGame game, SelfView self, WorldView world, int x, int y, int z) {
        EntityView own = selfEntity(game, self);
        double selfHealth = own == null ? 0 : own.health() + own.absorption();
        for (EntityView entity : EntityUtils.targets(game, 4, e -> "minecraft:end_crystal".equals(e.type()))) {
            if (own != null
                    && DamageUtils.explosionDamage(
                                    world, own, entity.x(), entity.y(), entity.z(), DamageUtils.CRYSTAL_POWER)
                            >= selfHealth) {
                continue;
            }
            if (Math.abs(entity.x() - (x + 0.5)) < 1.5
                    && Math.abs(entity.z() - (z + 0.5)) < 1.5
                    && Math.abs(entity.y() - y) < 2.5) {
                Rotations.Rotation aim =
                        Rotations.to(self.x(), self.eyeY(), self.z(), entity.x(), entity.y(), entity.z());
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
                self.attack(entity.id());
            }
        }
    }

    /** The client's own entity snapshot, for damage checks. */
    static EntityView selfEntity(MeteorGame game, SelfView self) {
        for (EntityView entity : game.entities()) {
            if (entity.isPlayer() && entity.distanceTo(self.x(), self.y(), self.z()) < 0.6) {
                return entity;
            }
        }
        return null;
    }
}
