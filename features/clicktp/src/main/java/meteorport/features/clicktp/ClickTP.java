package meteorport.features.clicktp;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * ClickTP: teleports you to the block you click on, Meteor's way.
 *
 * <p>A right click while the module is on raycasts up to two hundred blocks from your eyes, works
 * out the landing position on top of the hit block's face, and gets there by sending a short
 * burst of on-ground move packets followed by one position packet - the classic ranged-teleport
 * trick that keeps the server's distance check quiet.
 *
 * <p>Known gap against Meteor 1:1, and it is the module's core: the teleport packets can't be
 * constructed through the facade yet (PATCHES, P-09, packet construction). The port does the
 * click, the ray and the landing math; until the hook lands it reports once that the send is
 * missing and stays put. Meteor's guards (don't teleport when the crosshair is on an entity or
 * when you hold a block item) are also not portable - the facade can't tell block items from
 * others, and interaction results aren't visible.
 */
public final class ClickTP extends MeteorModule {

    private boolean warned;

    public ClickTP() {
        super("click-tp", "Click TP", "Teleports you to the block you click on.", MeteorCategory.MOVEMENT);
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onEnable() {
        warned = false;
    }

    private void onClick(int button) {
        if (button != ClickListener.RIGHT) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }

        HitView hit = self.raycast(200);
        if (!"block".equals(hit.kind())) {
            return;
        }

        int x = hit.blockX();
        int y = hit.blockY();
        int z = hit.blockZ();
        if (!world.block(x, y, z).isSolid()) {
            return;
        }

        double landingX = x + 0.5 + faceStepX(hit.face());
        double landingZ = z + 0.5 + faceStepZ(hit.face());
        double landingY = y + 1;
        double distance =
                Math.sqrt(square(landingX - self.x()) + square(landingY - self.y()) + square(landingZ - self.z()));

        // The send side needs hook P-09 (packet construction). The math above is the exact
        // packet plan: ceil(distance / 10) - 1 StatusOnly on-ground packets, then one Pos packet
        // at the landing point; distances beyond 200 blocks are refused like Meteor's cap.
        if (distance <= 200 && !warned) {
            warning("Teleport packets need hook P-09 (packet construction); nothing was sent.");
            warned = true;
        }
    }

    private double faceStepX(String face) {
        return switch (face) {
            case "east" -> 1;
            case "west" -> -1;
            default -> 0;
        };
    }

    private double faceStepZ(String face) {
        return switch (face) {
            case "south" -> 1;
            case "north" -> -1;
            default -> 0;
        };
    }

    private double square(double value) {
        return value * value;
    }
}
