package meteorport.features.noghostblocks;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.WorldView;

/**
 * No Ghost Blocks: keeps the client's world honest after your own actions.
 *
 * <p>Meteor cancels the client's optimistic block updates for the player's own breaking and
 * placing and lets the server's confirmation apply the change instead, so a rejected action
 * never leaves a phantom block. The port cancels the break side through {@code Events.BLOCK_BREAK}
 * (the game drops the client-side removal this tick and waits for the server) and re-checks the
 * position against {@code world().block} so a stale ghost can be reported.
 *
 * <p>Known gaps against Meteor 1:1: the place side. There's no place-block event in the port
 * yet, so optimistic placements can still leave ghosts until the hook lands (docs/meteor/
 * PATCHES.md, P-48; Meteor's {@code PlaceBlockEvent}, fired from its
 * {@code ClientPlayerInteractionManagerMixin}); the break half is best effort here, and the
 * placing toggle reports its dormancy once per enable.
 */
public final class NoGhostBlocks extends MeteorModule {

    private final BooleanSetting breaking = settings()
            .bool("breaking", "Breaking", true)
            .describedAs("Cancels the client-side removal of blocks you break.");
    private final BooleanSetting placing = settings()
            .bool("placing", "Placing", true)
            .describedAs("Needs the place-block event hook (P-48); ships dormant until then.");
    private final BooleanSetting reportStale = settings()
            .bool("report-stale", "Report stale blocks", false)
            .describedAs("Says when the cancelled block is still in the client's world a tick later.");

    private int lastX;
    private int lastY;
    private int lastZ;
    private String lastName = "";
    private boolean pending;
    private boolean placeWarned;

    public NoGhostBlocks() {
        super("noghostblocks", "No Ghost Blocks", "Prevents ghost blocks from your own actions.", MeteorCategory.WORLD);
        on(Events.BLOCK_BREAK, this::onBlockBreak);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        pending = false;
        placeWarned = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        if (placing.get() && !placeWarned) {
            placeWarned = true;
            info("The placing side needs the place-block hook; only the breaking side guards now.");
        }
        if (!pending) {
            return;
        }
        WorldView world = game.worldView();
        if (world == null) {
            pending = false;
            return;
        }
        pending = false;
        if (!reportStale.get()) {
            return;
        }
        String id = world.block(lastX, lastY, lastZ).id();
        if (id.equals(lastName)) {
            warning("Client still shows " + lastName + " at " + lastX + ", " + lastY + ", " + lastZ
                    + "; waiting for the server.");
        }
    }

    private void onBlockBreak(BlockBreak breakEvent) {
        MeteorGame game = meteor();
        if (game == null || !breaking.get()) {
            return;
        }
        lastX = breakEvent.x();
        lastY = breakEvent.y();
        lastZ = breakEvent.z();
        lastName = breakEvent.blockName();
        pending = true;
        breakEvent.cancel();
    }
}
