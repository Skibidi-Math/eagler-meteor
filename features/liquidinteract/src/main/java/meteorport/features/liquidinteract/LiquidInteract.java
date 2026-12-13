package meteorport.features.liquidinteract;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * LiquidInteract: allows you to interact with liquids.
 *
 * <p>The game's interaction ray passes through water and lava and lands on the solid block behind,
 * so you can't place against a liquid's surface. The port walks the view direction out to the
 * interaction range, and when the first non-air cell on the path is a liquid while the crosshair's
 * own ray missed (nothing solid in reach), a right click places against that liquid cell, entering
 * by the face the ray came in through.
 *
 * <p>Known gap against Meteor 1:1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor lets the
 * game's ray return liquid hits itself and routes the use event, both hands included. The port
 * can't change the game's ray or intercept the use yet, so it sends its own placement on the click
 * and the game's own use runs alongside as usual.
 */
public final class LiquidInteract extends MeteorModule {

    private static final float RANGE = 4.5f;

    private final BooleanSetting render = settings()
            .bool("render", "Render", true)
            .describedAs("Draws a box over the liquid cell a click would target.");

    /** The liquid cell found this tick, or a null face when there is none. */
    private int targetX;

    private int targetY;
    private int targetZ;
    private String targetFace = "";

    public LiquidInteract() {
        super("liquidinteract", "Liquid Interact", "Allows you to interact with liquids.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.CLICK, this::onClick);
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onDisable() {
        targetFace = "";
    }

    @Override
    protected void onTick() {
        targetFace = "";
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }
        // Only when the crosshair reaches nothing solid: otherwise the game handles the click.
        if (!"miss".equals(self.raycast(RANGE).kind())) {
            return;
        }

        double pitch = Math.toRadians(self.pitch());
        double yaw = Math.toRadians(self.yaw());
        double dirX = -Math.sin(yaw) * Math.cos(pitch);
        double dirY = -Math.sin(pitch);
        double dirZ = Math.cos(yaw) * Math.cos(pitch);
        double x = self.x();
        double y = self.eyeY();
        double z = self.z();
        int prevX = Integer.MIN_VALUE;
        int prevY = Integer.MIN_VALUE;
        int prevZ = Integer.MIN_VALUE;

        int steps = (int) (RANGE * 10);
        for (int i = 0; i < steps; i++) {
            x += dirX * 0.1;
            y += dirY * 0.1;
            z += dirZ * 0.1;
            int blockX = (int) Math.floor(x);
            int blockY = (int) Math.floor(y);
            int blockZ = (int) Math.floor(z);
            if (blockX == prevX && blockY == prevY && blockZ == prevZ) {
                continue;
            }
            prevX = blockX;
            prevY = blockY;
            prevZ = blockZ;
            BlockStateView block = world.block(blockX, blockY, blockZ);
            if (block.isAir() || block.isReplaceable()) {
                continue;
            }
            if (block.isLiquid()) {
                targetX = blockX;
                targetY = blockY;
                targetZ = blockZ;
                targetFace = entryFace(dirX, dirY, dirZ);
            }
            return;
        }
    }

    private void onWorld(WorldCanvas canvas) {
        if (!render.get() || targetFace.isEmpty()) {
            return;
        }
        RenderUtils.box(
                canvas, targetX, targetY, targetZ, targetX + 1, targetY + 1, targetZ + 1, 0x80CC0000, 0x14CC0000);
    }

    private void onClick(int button) {
        if (button != 1 || targetFace.isEmpty()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.heldItemId().isEmpty()) {
            return;
        }
        self.useBlock(targetX, targetY, targetZ, targetFace, self.sneaking());
        self.swingHand(false);
    }

    /** The face the ray entered the cell through, from the direction it travels. */
    private String entryFace(double dirX, double dirY, double dirZ) {
        double ax = Math.abs(dirX);
        double ay = Math.abs(dirY);
        double az = Math.abs(dirZ);
        if (ay >= ax && ay >= az) {
            return dirY < 0 ? "up" : "down";
        }
        if (ax >= az) {
            return dirX < 0 ? "east" : "west";
        }
        return dirZ < 0 ? "south" : "north";
    }
}
