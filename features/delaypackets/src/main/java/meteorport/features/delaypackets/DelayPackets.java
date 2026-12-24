package meteorport.features.delaypackets;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.LeaveListener;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.setting.BooleanSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.commands.Command;
import meteorport.commands.Commands;

/**
 * Delay Packets: holds the container packets back while it's on and sends them in order when it's
 * off, DupersUnited's Delay Packets (its {@code GuiPacketDelayManager}).
 *
 * <p>The mod pauses GUI-related packets &mdash; a container click and a container button &mdash;
 * so a menu can be worked without the server seeing it, and releases the queue on resume. {@code
 * All packets} holds the longer list of the mod's DelayPackets module instead. The
 * port holds these packets on {@link Events#PACKET_SEND} (cancelling keeps the game from
 * sending them; the raw packets wait in the module's queue) and releases through {@link
 * MeteorGame#sendPacket}, in order, when the module turns off. The release sends through the same
 * funnel, so a re-enabled module re-captures what comes after &mdash; the release path marks
 * itself so its own packets pass.
 */
public final class DelayPackets extends MeteorModule {

    /** One held packet: the game's own object and the type name it arrived with. */
    record Held(String typeName, Object raw) {}

    final BooleanSetting containerClicks = settings()
            .bool("container-clicks", "Container clicks", true)
            .describedAs("Holds ServerboundContainerClickPacket back while the module is on.");
    final BooleanSetting containerButtons = settings()
            .bool("container-buttons", "Container buttons", true)
            .describedAs("Holds ServerboundContainerButtonClickPacket back while the module is on.");

    final BooleanSetting allPackets = settings().bool("all-packets", "All packets", false);

    /** Every type the mod's DelayPackets module holds, nested kinds under their outer name. */
    private static final Set<String> ALL_PACKETS = Set.of(
            "ServerboundAcceptTeleportationPacket",
            "ServerboundAttackPacket",
            "ServerboundBlockEntityTagQueryPacket",
            "ServerboundChatCommandPacket",
            "ServerboundChatPacket",
            "ServerboundChunkBatchReceivedPacket",
            "ServerboundClientCommandPacket",
            "ServerboundClientInformationPacket",
            "ServerboundClientTickEndPacket",
            "ServerboundConfigurationAcknowledgedPacket",
            "ServerboundContainerButtonClickPacket",
            "ServerboundContainerClickPacket",
            "ServerboundContainerClosePacket",
            "ServerboundCustomClickActionPacket",
            "ServerboundCustomPayloadPacket",
            "ServerboundEditBookPacket",
            "ServerboundInteractPacket",
            "ServerboundKeepAlivePacket",
            "ServerboundMovePlayerPacket",
            "ServerboundMoveVehiclePacket",
            "ServerboundPaddleBoatPacket",
            "ServerboundPlaceRecipePacket",
            "ServerboundPlayerActionPacket",
            "ServerboundPlayerInputPacket",
            "ServerboundRecipeBookChangeSettingsPacket",
            "ServerboundRecipeBookSeenRecipePacket",
            "ServerboundRenameItemPacket",
            "ServerboundResourcePackPacket",
            "ServerboundSeenAdvancementsPacket",
            "ServerboundSetBeaconPacket",
            "ServerboundSetCarriedItemPacket",
            "ServerboundSetCommandBlockPacket",
            "ServerboundSetCreativeModeSlotPacket",
            "ServerboundSignUpdatePacket",
            "ServerboundSwingPacket",
            "ServerboundUseItemOnPacket",
            "ServerboundUseItemPacket");

    /** The held packets, in the order they arrived (the mod's ConcurrentLinkedQueue). */
    private final ArrayDeque<Held> queue = new ArrayDeque<>();

    /** True while the release path is sending: its packets pass even with the module on. */
    private boolean releasing;

    public DelayPackets() {
        super(
                "delaypackets",
                "Delay Packets",
                "Holds the container packets back until you resume.",
                MeteorCategory.PACKET);
        on(Events.PACKET_SEND, (PacketListener) this::onPacket);
        on(Events.JOIN, (JoinListener) server -> stop());
        on(Events.LEAVE, (LeaveListener) this::stop);
        Commands.register(new Command(
                "delaypackets",
                "delaypackets <on|off|status>",
                "Toggles holding the container packets; turning it off sends what was held.",
                this::onCommand));
    }

    @Override
    protected void onDisable() {
        release();
    }

    @Override
    protected void onEnable() {
        // A fresh hold starts empty: what an earlier hold kept is already released.
        queue.clear();
    }

    /** A hold never outlives its world, as in the mod; what was held is dropped. */
    private void stop() {
        queue.clear();
        if (isEnabled()) {
            toggle();
        }
    }

    private void onPacket(PacketEvent packet) {
        if (!isEnabled() || releasing) {
            return;
        }
        if (!holds(packet.typeName())) {
            return;
        }
        Object raw = packet.raw();
        if (raw == null) {
            return;
        }
        // Held silently, the mod's queue: the chat says so on release and on status, not on
        // every packet.
        queue.addLast(new Held(packet.typeName(), raw));
        packet.cancel();
    }

    /** Whether this packet's type is one the settings hold back. */
    boolean holds(String typeName) {
        int nested = typeName.indexOf('$');
        if (allPackets.get() && ALL_PACKETS.contains(nested < 0 ? typeName : typeName.substring(0, nested))) {
            return true;
        }
        return (containerClicks.get() && typeName.startsWith("ServerboundContainerClickPacket"))
                || (containerButtons.get() && typeName.startsWith("ServerboundContainerButtonClickPacket"));
    }

    /** Sends everything held, in order, the mod's flush on resume. */
    private void release() {
        if (queue.isEmpty()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            queue.clear();
            return;
        }
        List<Held> held = new ArrayList<>(queue);
        queue.clear();
        releasing = true;
        try {
            for (Held packet : held) {
                incari.framework.event.PacketEvent event = new incari.framework.event.PacketEvent();
                event.reset(packet.typeName(), packet.raw());
                game.sendPacket(event);
            }
        } finally {
            releasing = false;
        }
        info("Released " + held.size() + " packet(s).");
    }

    /** How many packets the hold keeps right now (the HUD line, the status command). */
    public int held() {
        return queue.size();
    }

    private void onCommand(Command.Context context) {
        String arg = context.args().isEmpty() ? "status" : context.args().get(0).toLowerCase(java.util.Locale.ROOT);
        switch (arg) {
            case "on" -> {
                if (!isEnabled()) {
                    toggle();
                }
                context.info("Delay Packets on.");
            }
            case "off" -> {
                if (isEnabled()) {
                    toggle();
                }
                context.info("Delay Packets off.");
            }
            case "status" ->
                context.info(
                        isEnabled() ? "Delay Packets on, " + queue.size() + " packet(s) held." : "Delay Packets off.");
            default -> context.error("Usage: .delaypackets <on|off|status>");
        }
    }
}
