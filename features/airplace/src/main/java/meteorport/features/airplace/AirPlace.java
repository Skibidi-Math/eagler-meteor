package meteorport.features.airplace;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import org.jspecify.annotations.Nullable;

/**
 * AirPlace: places a block where your crosshair points, even when it points at nothing.
 *
 * <p>The port watches the crosshair ray: while it meets no block within the normal interaction
 * range, a longer ray (the custom range) looks for the first block past it, and a right click
 * places against that block's face, into the neighbouring cell when that cell is replaceable. The
 * overlay shows the target while the crosshair is in the air, Meteor's way.
 *
 * <p>Known gaps against Meteor 1:1: Meteor intercepts the use-item event itself and only acts for
 * block-like items; the port can't intercept the game's use yet (docs/meteor/PATCHES.md, P-41
 * mining control) or read the held item's kind (P-31 item-use state), so any right click over the
 * air target becomes a placement attempt and the game's own use runs alongside.
 */
public final class AirPlace extends MeteorModule {

    /** The game's own block interaction range, used to tell "crosshair in the air" from a hit. */
    private static final float NORMAL_RANGE = 4.5f;

    private final BooleanSetting render = settings().bool("render", "Render", true);
    private final ColorSetting sideColor = settings().color("side-color", "Side color", 0xCC0000);
    private final ColorSetting lineColor = settings().color("line-color", "Line color", 0xCC0000);
    private final BooleanSetting customRange = settings().bool("custom-range", "Custom range", false);
    private final FloatSetting range = settings()
            .decimal("range", "Range", 0, 6, 0.1f, 5)
            .describedAs("How far the placement ray reaches past the crosshair.");

    /** The block the placement ray met, and the face to place against; empty when idle. */
    private int targetX;

    private int targetY;
    private int targetZ;
    private String targetFace = "";

    public AirPlace() {
        super("airplace", "Air Place", "Places a block where your crosshair is pointing at.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onDisable() {
        targetFace = "";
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
            targetFace = "";
            return;
        }

        // The module only acts while the crosshair itself meets nothing in normal reach.
        HitView crosshair = self.raycast(NORMAL_RANGE);
        if (!"miss".equals(crosshair.kind())) {
            targetFace = "";
            return;
        }

        float reach = customRange.get() ? range.get() : NORMAL_RANGE;
        double pitch = Math.toRadians(self.pitch());
        double yaw = Math.toRadians(self.yaw());
        double dirX = -Math.sin(yaw) * Math.cos(pitch);
        double dirY = -Math.sin(pitch);
        double dirZ = Math.cos(yaw) * Math.cos(pitch);
        HitView hit = world.raycast(self.x(), self.eyeY(), self.z(), dirX, dirY, dirZ, reach);
        if (!"block".equals(hit.kind())) {
            targetFace = "";
            return;
        }
        targetX = hit.blockX();
        targetY = hit.blockY();
        targetZ = hit.blockZ();
        targetFace = hit.face();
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
        WorldView world = game.worldView();
        if (self == null || world == null || self.heldItemId().isEmpty()) {
            return;
        }
        BlockStateView neighbour = neighbour(world);
        if (neighbour == null || !neighbour.isReplaceable()) {
            return;
        }
        self.useBlock(targetX, targetY, targetZ, targetFace, self.sneaking());
        self.swingHand(false);
    }

    private void onWorld(WorldCanvas canvas) {
        if (!render.get() || targetFace.isEmpty()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null || game.worldView() == null) {
            return;
        }
        BlockStateView neighbour = neighbour(game.worldView());
        if (neighbour == null || !neighbour.isReplaceable()) {
            return;
        }
        RenderUtils.box(
                canvas,
                targetX,
                targetY,
                targetZ,
                targetX + 1,
                targetY + 1,
                targetZ + 1,
                lineColor.get(),
                RenderUtils.withAlpha(sideColor.get(), 10));
    }

    /** The cell a placement against the target's face would fill, or null off world. */
    private @Nullable BlockStateView neighbour(WorldView world) {
        int x = targetX;
        int y = targetY;
        int z = targetZ;
        switch (targetFace) {
            case "up" -> y++;
            case "down" -> y--;
            case "north" -> z--;
            case "south" -> z++;
            case "west" -> x--;
            case "east" -> x++;
            default -> {
                return null;
            }
        }
        return world.block(x, y, z);
    }
}
