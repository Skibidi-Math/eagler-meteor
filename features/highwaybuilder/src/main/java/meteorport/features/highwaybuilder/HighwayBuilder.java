package meteorport.features.highwaybuilder;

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

/**
 * Highway Builder: digs and paves a tunnel along an axis.
 *
 * <p>The port picks a direction, then walks the tunnel profile ahead of the player: cells at
 * foot and head height that are solid are marked to dig, and a missing floor is paved with the
 * chosen material, placed through {@code self().useBlock} on the support's face with a
 * PRIORITY_HIGH rotation. The selection and target are drawn on the world canvas.
 *
 * <p>Known gaps against Meteor 1:1: Meteor hands the work to Baritone, which digs the whole
 * profile with the game's break sequence; the port marks the dig targets and turns, but the
 * continuous destroy packets need the mining-control hook (docs/meteor/PATCHES.md, P-41, Meteor's
 * {@code ClientPlayerInteractionManagerMixin}), and the walking itself stays with the player
 * (no pathing in the browser port yet). Until the hook lands, dig the marked blocks by hand and
 * the module paves behind them.
 */
public final class HighwayBuilder extends MeteorModule {

    private enum Direction {
        North("North", 0, -1),
        South("South", 0, 1),
        East("East", 1, 0),
        West("West", -1, 0);

        private final String label;
        private final int stepX;
        private final int stepZ;

        Direction(String label, int stepX, int stepZ) {
            this.label = label;
            this.stepX = stepX;
            this.stepZ = stepZ;
        }
    }

    private enum Material {
        Obsidian("Obsidian", "minecraft:obsidian"),
        Cobblestone("Cobblestone", "minecraft:cobblestone"),
        Netherrack("Netherrack", "minecraft:netherrack"),
        Dirt("Dirt", "minecraft:dirt");

        private final String label;
        private final String itemId;

        Material(String label, String itemId) {
            this.label = label;
            this.itemId = itemId;
        }
    }

    private final ChoiceSetting<Direction> direction =
            settings().choice("direction", "Direction", Direction.values(), Direction.North, value -> value.label);
    private final ChoiceSetting<Material> material = settings()
            .choice("material", "Paving material", Material.values(), Material.Obsidian, value -> value.label);
    private final IntSetting depth =
            settings().integer("depth", "Depth", 1, 6, 4).describedAs("How many blocks ahead the module works on.");
    private final BooleanSetting paveFloor = settings()
            .bool("pave-floor", "Pave floor", true)
            .describedAs("Fills missing floor blocks ahead with the material.");

    private int digX;
    private int digY;
    private int digZ;
    private boolean hasDigTarget;
    private int paveX;
    private int paveY;
    private int paveZ;
    private boolean hasPaveTarget;

    public HighwayBuilder() {
        super("highwaybuilder", "Highway Builder", "Digs and paves a tunnel along an axis.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        hasDigTarget = false;
        hasPaveTarget = false;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (hasDigTarget) {
            RenderUtils.box(
                    canvas,
                    digX,
                    digY,
                    digZ,
                    digX + 1,
                    digY + 1,
                    digZ + 1,
                    RenderUtils.withAlpha(0xCC0000, 50),
                    RenderUtils.withAlpha(0xCC0000, 255));
        }
        if (hasPaveTarget) {
            RenderUtils.box(
                    canvas,
                    paveX,
                    paveY,
                    paveZ,
                    paveX + 1,
                    paveY + 1,
                    paveZ + 1,
                    RenderUtils.withAlpha(0x00CC66, 50),
                    RenderUtils.withAlpha(0x00CC66, 255));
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
        Direction dir = direction.get();
        int footY = (int) Math.floor(self.y());
        hasDigTarget = false;
        hasPaveTarget = false;

        for (int i = 1; i <= depth.get(); i++) {
            int x = (int) Math.floor(self.x()) + dir.stepX * i;
            int z = (int) Math.floor(self.z()) + dir.stepZ * i;

            BlockStateView feet = world.block(x, footY, z);
            BlockStateView head = world.block(x, footY + 1, z);
            if (!feet.isAir() && !feet.isLiquid()) {
                setDig(x, footY, z);
            } else if (!head.isAir() && !head.isLiquid()) {
                setDig(x, footY + 1, z);
            } else if (paveFloor.get() && !world.block(x, footY - 1, z).isFullCube()) {
                pave(world, self, x, footY, z);
            }
            if (hasDigTarget) {
                Rotations.Rotation aim =
                        Rotations.to(self.x(), self.eyeY(), self.z(), digX + 0.5, digY + 0.5, digZ + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
                self.swingHand(false);
                return;
            }
        }
    }

    private void setDig(int x, int y, int z) {
        digX = x;
        digY = y;
        digZ = z;
        hasDigTarget = true;
    }

    private void pave(WorldView world, SelfView self, int x, int y, int z) {
        int slot = InvUtils.findHotbar(self, material.get().itemId);
        if (slot < 0) {
            return;
        }
        BlockStateView below = world.block(x, y - 1, z);
        if (below.isAir() || below.isLiquid()) {
            return;
        }
        paveX = x;
        paveY = y;
        paveZ = z;
        hasPaveTarget = true;
        InvUtils.select(self, slot);
        Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), x + 0.5, y, z + 0.5);
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        self.useBlock(x, y - 1, z, "up", false);
        self.swingHand(false);
    }
}
