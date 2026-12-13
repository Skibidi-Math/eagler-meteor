package meteorport.features.collisions;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Collisions: keeps you out of blocks and areas the game lets you into.
 *
 * <p>What works now: the unloaded-chunk wall. Meteor cancels the player's move when the chunk
 * they're walking into isn't loaded, and drops the movement packets that would say otherwise.
 * The port does the same through {@code Events.MOVE} (zeroing the step's horizontal motion when
 * the destination chunk isn't loaded) and through {@code Events.PACKET_SEND} for the movement
 * packets, checked against the player's own position as a close approximation of the packet's.
 *
 * <p>What needs the hook: the per-block collision shape edits (docs/meteor/PATCHES.md, P-20;
 * Meteor's {@code CollisionShapeEvent}, fired from its world collision mixins). The magma-block
 * wall and the make-blocks-solid list can't reshape the world's collision boxes from a module
 * until that event exists, so their settings ship but stay dormant; the world-border removal is
 * likewise inside the shape hook.
 */
public final class Collisions extends MeteorModule {

    private final BooleanSetting magma = settings()
            .bool("magma", "Magma", false)
            .describedAs(
                    "Holds you on top of magma blocks instead of sinking in; an approximation until the collision hook (P-20).");
    private final BooleanSetting unloadedChunks = settings()
            .bool("unloaded-chunks", "Unloaded chunks", false)
            .describedAs("Stops you from moving into unloaded chunks.");
    private final BooleanSetting cancelMovePackets = settings()
            .bool("cancel-move-packets", "Cancel move packets", true)
            .describedAs("Drops movement packets while the player's chunk is unloaded.")
            .visibleWhen(unloadedChunks::get);

    public Collisions() {
        super("collisions", "Collisions", "Adds collision where the game has none.", MeteorCategory.WORLD);
        on(Events.MOVE, this::onMove);
        on(Events.PACKET_SEND, this::onPacketSend);
    }

    private void onMove(PlayerMove move) {
        if (!unloadedChunks.get()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        WorldView world = game.worldView();
        SelfView self = game.self();
        if (world == null || self == null) {
            return;
        }
        int chunkX = (int) Math.floor((self.x() + move.x()) / 16.0);
        int chunkZ = (int) Math.floor((self.z() + move.z()) / 16.0);
        if (!world.isLoaded(chunkX * 16, chunkZ * 16)) {
            move.setX(0);
            move.setZ(0);
        }
        if (magma.get() && move.y() < 0) {
            // No collision-shape hook (P-20) to make the block's top solid, so hold the player
            // at the current height when the step would sink their feet into a magma cell.
            meteorport.game.BlockStateView feet =
                    world.block(self.x() + move.x(), self.y() + move.y(), self.z() + move.z());
            if (feet.id().equals("minecraft:magma_block")
                    && !world.block(self.x(), self.y(), self.z()).id().equals("minecraft:magma_block")) {
                move.setY(0);
            }
        }
    }

    private void onPacketSend(PacketEvent packet) {
        if (!cancelMovePackets.get() || !unloadedChunks.get()) {
            return;
        }
        String type = packet.typeName();
        if (!type.startsWith("ServerboundMovePlayerPacket")) {
            return;
        }
        MeteorGame game = meteor();
        WorldView world = game == null ? null : game.worldView();
        SelfView self = game == null ? null : game.self();
        if (world == null || self == null) {
            return;
        }
        if (!world.isLoaded((int) Math.floor(self.x()), (int) Math.floor(self.z()))) {
            packet.cancel();
        }
    }
}
