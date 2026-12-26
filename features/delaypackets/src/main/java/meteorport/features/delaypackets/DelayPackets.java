package meteorport.features.delaypackets;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.setting.ActionSetting;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.Key;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.commands.Command;
import meteorport.commands.Commands;

/**
 * Delay Packets: DupersUnited's PacketDelayModule and its blink, whole.
 *
 * <p>The mod's module is a button: toggling it opens the packet list and turns itself back off,
 * exactly what this port does with its settings screen (the packet kinds are the settings). The
 * list is the mod's own &mdash; every packet kind it registers, the same names, the same order,
 * each ALLOW (on) or PAUSE (off), a Clear button, and the mode: blink-all (the mod's default)
 * holds every kind on the list while the blink is on; Select Packets holds only the kinds marked
 * PAUSE.
 *
 * <p>The blink is the mod's PacketPauseKeybind: the module's own key, F7 as the mod ships it,
 * pauses the targeted packets &mdash; they wait in the queue instead of going out &mdash; and
 * resumes them in order, with the mod's chat lines ("Packets are now paused.", "Sent N packets.",
 * "Packets are now resumed."). Shift with the key cancels instead of sending ("Blink cancelled,
 * cleared N packets."), and cancels with nothing paused say so ("Cannot cancel packets because
 * blink is not active."). The port's key is the module's toggle key, so it fires with the module
 * off, as the mod's keybind does; the same press with no world joined does nothing, and leaving
 * the world drops what was held without a word.
 *
 * <p>Two 26.3 renames ride along: the swing packet the mod knew as ServerboundSwingPacket is
 * ServerboundPunchPacket now, and a signed command can also arrive as
 * ServerboundChatCommandSignedPacket, so CommandExec covers both. The port also caps the queue
 * (4096, the oldest kept): the mod's was unbounded, and an overnight blink-all would hold a
 * browser's memory hostage.
 */
public final class DelayPackets extends MeteorModule {

    /** F7's scancode, the mod's blink bind (HID 0x40, as SDL numbers it). */
    private static final int F7 = 64;

    /** The queue's cap: past this, packets pass through rather than piling higher. */
    private static final int MAX_HELD = 4096;

    /** One held packet: the game's own object and the type name it arrived with. */
    record Held(String typeName, Object raw) {}

    /** One holdable packet kind: the mod's addPacket(name, class), its setting ALLOW/PAUSE. */
    private static final class Kind {

        /** The packet classes this kind covers, without their package (PacketEvent.typeName()). */
        final String[] classNames;

        /** ALLOW (true) or PAUSE (false), the mod's screen toggle. */
        final BooleanSetting setting;

        Kind(BooleanSetting setting, String... classNames) {
            this.classNames = classNames;
            this.setting = setting;
        }
    }

    /** The mod's packet list, in its order: movement, interaction, inventory, chat, technical. */
    private final List<Kind> kinds = new ArrayList<>();

    /**
     * The mod's two modes: off, every kind on the list is held while the blink is on (its
     * "DELAY ALL PACKETS"); on, only the kinds marked PAUSE (its "SELECT PACKETS").
     */
    final BooleanSetting selective = settings()
            .bool("selective", "Select packets", false)
            .describedAs("Off: every packet kind below is held while the blink is on (the mod's DELAY"
                    + " ALL PACKETS). On: only the kinds set to PAUSE are held (its SELECT"
                    + " PACKETS).");

    /** True while turning off just to open the settings: nothing is held, nothing to release. */
    private boolean configuring;

    /** True while the cancel path turns the module off: the queue is dropped, not sent. */
    private boolean cancelling;

    /**
     * True while a momentary enable turns straight back off (Shift with the key, nothing paused):
     * the release path has nothing to say and must not say it.
     */
    private boolean quiet;

    /** True while the on command turns the module on: the blink path, not the config button. */
    private boolean startBlink;

    /** True while the release path is sending: its packets pass even with the blink on. */
    private boolean releasing;

    /** The held packets, in the order they arrived (the mod's ConcurrentLinkedQueue). */
    private final ArrayDeque<Held> queue = new ArrayDeque<>();

    public DelayPackets() {
        super(
                "delaypackets",
                "Delay Packets",
                "Let's you customize which packets get disabled.",
                MeteorCategory.PACKET);
        // The mod's blink bind (its PacketPauseKeybind, F7): the module's own key fires with the
        // module off, so the blink needs no enabled module to start. Shipped as the default too -
        // the profile load resets a setting the profile doesn't carry to its default, and the
        // old set()-only bind was wiped to none at startup (the blink key was dead on every
        // profile; the fixed format-3 migration also drops the wiped none from saved ones).
        shipsToggleKey(Key.keyboard(F7));

        // Movement.
        addPacket("Position", "ServerboundMovePlayerPacket$Pos");
        addPacket("Rotation", "ServerboundMovePlayerPacket$Rot");
        addPacket("PositionLook", "ServerboundMovePlayerPacket$PosRot");
        addPacket("GroundOnly", "ServerboundMovePlayerPacket$StatusOnly");
        addPacket("VehicleMove", "ServerboundMoveVehiclePacket");
        addPacket("PlayerInput", "ServerboundPlayerInputPacket");
        addPacket("BoatPaddle", "ServerboundPaddleBoatPacket");
        addPacket("TeleportConfirm", "ServerboundAcceptTeleportationPacket");
        addPacket("TickEnd", "ServerboundClientTickEndPacket");

        // Interaction.
        addPacket("PlayerAction", "ServerboundPlayerActionPacket");
        addPacket("InteractBlock", "ServerboundUseItemOnPacket");
        addPacket("InteractEntity", "ServerboundAttackPacket");
        addPacket("EntityInteract", "ServerboundInteractPacket");
        addPacket("InteractItem", "ServerboundUseItemPacket");
        // The swing packet the mod registered, under the name 26.3 gives it.
        addPacket("HandSwing", "ServerboundPunchPacket");
        addPacket("ClientCommand", "ServerboundClientCommandPacket");
        addPacket("UpdateSlot", "ServerboundSetCarriedItemPacket");

        // Inventory.
        addPacket("ClickSlot", "ServerboundContainerClickPacket");
        addPacket("CloseScreen", "ServerboundContainerClosePacket");
        addPacket("ButtonClick", "ServerboundContainerButtonClickPacket");
        addPacket("CreativeAction", "ServerboundSetCreativeModeSlotPacket");
        addPacket("CraftRequest", "ServerboundPlaceRecipePacket");
        addPacket("RecipeBookData", "ServerboundRecipeBookChangeSettingsPacket");
        addPacket("RecipeCategory", "ServerboundRecipeBookSeenRecipePacket");
        addPacket("DialogAction", "ServerboundCustomClickActionPacket");

        // Chat, command & data stuff.
        addPacket("ChatMessage", "ServerboundChatPacket");
        // 26.3 splits the command packet: an unsigned and a signed kind. Both are the mod's
        // CommandExec.
        addPacket("CommandExec", "ServerboundChatCommandPacket", "ServerboundChatCommandSignedPacket");
        addPacket("UpdateSign", "ServerboundSignUpdatePacket");
        addPacket("UpdateCommandBlock", "ServerboundSetCommandBlockPacket");
        addPacket("UpdateBeacon", "ServerboundSetBeaconPacket");
        addPacket("BookUpdate", "ServerboundEditBookPacket");
        addPacket("RenameItem", "ServerboundRenameItemPacket");

        // Technical packets.
        addPacket("KeepAlive", "ServerboundKeepAlivePacket");
        addPacket("ClientStatus", "ServerboundClientInformationPacket");
        addPacket("CustomPayload", "ServerboundCustomPayloadPacket");
        addPacket("AdvancementTab", "ServerboundSeenAdvancementsPacket");
        addPacket("ResourcePackStatus", "ServerboundResourcePackPacket");
        addPacket("QueryBlockNbt", "ServerboundBlockEntityTagQueryPacket");
        addPacket("ChunkAck", "ServerboundChunkBatchReceivedPacket");
        addPacket("ReconfigAck", "ServerboundConfigurationAcknowledgedPacket");

        // The mod's Clear Packets button: every kind back to ALLOW.
        settings().add(new ActionSetting("clear-packets", "Clear Packets", "Clear Packets", () -> {
            for (Kind kind : kinds) {
                kind.setting.set(true);
            }
        }));

        on(Events.PACKET_SEND, (PacketListener) this::onPacket);
        on(Events.LEAVE, this::onLeave);
        Commands.register(new Command(
                "delaypackets",
                "delaypackets <on|off|cancel|status>",
                "The mod's blink: on holds the targeted packets, off sends them, cancel drops" + " them.",
                this::onCommand));
    }

    /** The mod's addPacket: one kind, its setting ALLOW by default. */
    private void addPacket(String name, String... classNames) {
        BooleanSetting setting = settings()
                .bool(name.toLowerCase(Locale.ROOT), name, true)
                .describedAs("ALLOW sends this packet kind while the blink is on; PAUSE holds it.");
        kinds.add(new Kind(setting, classNames));
    }

    /**
     * The module's on is two different things, as the mod's is: the key (or the on command) starts
     * the blink; anything else &mdash; the menu's card, {@code .toggle}, a profile &mdash; is the
     * mod's button, which opens the packet list and turns straight back off.
     */
    @Override
    protected void onEnable() {
        boolean shift = shiftDown();
        if (startBlink || (toggleKey().isDown() && !shift)) {
            // No world, no blink: the mod's keybind returns before it pauses anything ("if
            // (mc.getConnection() == null) return;"), and the port's own javadoc promises the
            // same. Quiet: the module turns back off with nothing held and nothing said.
            MeteorGame game = meteor();
            if (game == null || game.self() == null) {
                quiet = true;
                try {
                    setEnabled(false);
                } finally {
                    quiet = false;
                }
                return;
            }
            // The blink starts: a fresh hold, the mod's queue, empty.
            queue.clear();
            info("Packets are now paused.");
            return;
        }
        if (toggleKey().isDown() && shift) {
            // Shift with the key cancels &mdash; but nothing is paused to cancel. The turn-off
            // is quiet: there was no blink, so the release path has nothing to say.
            info("Cannot cancel packets because blink is not active.");
            quiet = true;
            try {
                setEnabled(false);
            } finally {
                quiet = false;
            }
            return;
        }
        // The mod's button: open the packet list (the settings screen over whatever's showing),
        // the module off again so nothing is held while it's configured.
        configuring = true;
        try {
            setEnabled(false);
        } finally {
            configuring = false;
        }
        MeteorGame game = meteor();
        if (game != null) {
            game.openModuleSettings(id());
        }
    }

    /** The blink's off: send what was held, or drop it (cancel, Shift with the key, world left). */
    @Override
    protected void onDisable() {
        if (configuring || quiet) {
            // The button path, or a momentary enable: nothing was held, nothing to say.
            return;
        }
        List<Held> held = new ArrayList<>(queue);
        queue.clear();
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            // No world (it was left, or the profile turned the module off at the title): the
            // mod's queue is dropped without a word.
            return;
        }
        if (cancelling || game.shiftDown()) {
            info("Blink cancelled, cleared " + held.size() + " packets.");
            return;
        }
        releasing = true;
        try {
            for (Held packet : held) {
                PacketEvent resend = new PacketEvent();
                resend.reset(packet.typeName(), packet.raw());
                game.sendPacket(resend);
            }
        } finally {
            releasing = false;
        }
        info("Sent " + held.size() + " packets.");
        info("Packets are now resumed.");
    }

    /** While the blink is on: the targeted packets wait in the queue instead of going out. */
    private void onPacket(PacketEvent packet) {
        if (releasing || queue.size() >= MAX_HELD) {
            return;
        }
        if (!holds(packet.typeName())) {
            return;
        }
        Object raw = packet.raw();
        if (raw == null) {
            return;
        }
        queue.addLast(new Held(packet.typeName(), raw));
        packet.cancel();
    }

    /**
     * The world was left: what was held is gone with it, and the mod force-resumes here (its
     * WorldEvent toggles the pause off on join and disconnect, without a word) - the blink
     * ends quietly, so the next world doesn't open with packets silently held.
     */
    private void onLeave() {
        queue.clear();
        if (isEnabled()) {
            quiet = true;
            try {
                setEnabled(false);
            } finally {
                quiet = false;
            }
        }
    }

    /**
     * Whether this packet's kind is one the blink holds: in blink-all every kind on the list, in
     * Select Packets only the kinds marked PAUSE (the mod's syncTargets).
     */
    boolean holds(String typeName) {
        for (Kind kind : kinds) {
            for (String className : kind.classNames) {
                if (className.equals(typeName)) {
                    return !selective.get() || !kind.setting.get();
                }
            }
        }
        return false;
    }

    /** How many packets the hold keeps right now (the status command). */
    public int held() {
        return queue.size();
    }

    /** Whether either Shift is held (the mod's isShiftDown, both shifts). */
    private boolean shiftDown() {
        MeteorGame game = meteor();
        return game != null && game.shiftDown();
    }

    private void onCommand(Command.Context context) {
        String arg = context.args().isEmpty() ? "status" : context.args().get(0).toLowerCase(Locale.ROOT);
        switch (arg) {
            case "on" -> {
                if (!isEnabled()) {
                    // The blink path, not the button: onEnable reads this flag before anything.
                    startBlink = true;
                    try {
                        setEnabled(true);
                    } finally {
                        startBlink = false;
                    }
                }
            }
            case "off" -> {
                if (isEnabled()) {
                    setEnabled(false);
                }
            }
            case "cancel" -> {
                if (isEnabled()) {
                    // Drops what was held: the mod's Shift with the key.
                    cancelling = true;
                    try {
                        setEnabled(false);
                    } finally {
                        cancelling = false;
                    }
                } else {
                    context.error("Cannot cancel packets because blink is not active.");
                }
            }
            case "status" ->
                context.info(
                        isEnabled() ? "Delay Packets on, " + queue.size() + " packet(s) held." : "Delay Packets off.");
            default -> context.error("Usage: .delaypackets <on|off|cancel|status>");
        }
    }
}
