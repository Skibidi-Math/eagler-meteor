package incari.client.modules;

import incari.framework.ModuleSystem;
import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.SuggestionsEvent;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorGame;
import meteorport.game.BlockStateView;
import meteorport.game.EntityView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.game.WorldView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The port's facade views ({@link MeteorGame}, docs/meteor/PATCHES.md) over the client's own
 * classes: the local player, the world's blocks, the entities the client knows. The same reused
 * snapshot style ModuleGame's Player uses, so a module's reads cost nothing per frame.
 * Game thread.
 */
public final class MeteorGameViews {

    private static final Logger LOGGER = LoggerFactory.getLogger(MeteorGameViews.class);
    private static final Self SELF = new Self();
    private static final World WORLD = new World();
    private static final List<EntityView> ENTITIES = new ArrayList<>();
    private static final List<EntitySnapshot> ENTITY_POOL = new ArrayList<>();
    private static final Miss MISS = new Miss();
    private static final BlockState AIR = new BlockState(null);
    private static final BlockHit BLOCK_HIT = new BlockHit();
    private static final EntityHit ENTITY_HIT = new EntityHit();

    private MeteorGameViews() {}

    /** The local player view, or null before a world. */
    public static @Nullable SelfView self() {
        return Minecraft.getInstance().player != null ? SELF : null;
    }

    /** The client world view, or null before a world. */
    public static @Nullable WorldView worldView() {
        return Minecraft.getInstance().level != null ? WORLD : null;
    }

    /** Every entity the client renders, as this tick's snapshots. */
    public static List<EntityView> entities() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return List.of();
        }
        ENTITIES.clear();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity == Minecraft.getInstance().player || entity instanceof ItemEntity) {
                continue;
            }
            EntitySnapshot snapshot = pool(entity);
            snapshot.fill(entity);
            ENTITIES.add(snapshot);
        }
        return ENTITIES;
    }

    /** The entity with this network id, or null. */
    public static @Nullable EntityView entity(int id) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        Entity entity = level.getEntity(id);
        if (entity == null) {
            return null;
        }
        EntitySnapshot snapshot = pool(entity);
        snapshot.fill(entity);
        return snapshot;
    }

    private static EntitySnapshot pool(Entity entity) {
        while (ENTITY_POOL.size() <= ENTITIES.size()) {
            ENTITY_POOL.add(new EntitySnapshot());
        }
        return ENTITY_POOL.get(ENTITIES.size());
    }

    /** The frame's partial tick, for smoothing renders. */
    public static float tickDelta() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    /** Sends a chat message or command exactly as typed, bypassing the send event. */
    public static void sendChat(String message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (message.startsWith("/")) {
            player.connection.sendCommand(message.substring(1));
        } else {
            player.connection.sendChat(message);
        }
    }

    /**
     * Sends a chat message past the gate and the port's listeners entirely (the say command,
     * Meteor's raw {@code ServerboundChatPacket}): a "."-prefixed message goes out as chat, and
     * no {@code CHAT_SEND} fires.
     */
    public static void sendChatSilently(String message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (message.startsWith("/")) {
            player.connection.sendCommand(message.substring(1));
            return;
        }
        chatPassthrough = true;
        try {
            player.connection.sendChat(message);
        } finally {
            chatPassthrough = false;
        }
    }

    /** While true, packets going out skip the port's send listeners (a silent flush). */
    private static boolean sendingSilently;

    /** Sends a packet the game already made without the port's listeners seeing it again. */
    public static void sendPacketSilently(PacketEvent packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(packet.raw() instanceof Packet<?> made)) {
            return;
        }
        sendingSilently = true;
        try {
            player.connection.send(made);
        } finally {
            sendingSilently = false;
        }
    }

    /**
     * Prints a line in the chat HUD, Meteor's feedback channel: {@code [source] message} with the
     * bracket part grey. Queued, like {@link #showMessage}: a module may report mid-frame. With
     * no player the toast still shows it — nothing is lost on the title screen.
     */
    private static final SystemToast.SystemToastId FEEDBACK = new SystemToast.SystemToastId();

    public static void chatLine(String source, String message) {
        chatLine(source, message, false);
    }

    /** The error variant: the message in red, Meteor's {@code ChatUtils.error}. */
    public static void chatLine(String source, String message, boolean error) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            Component line = Component.literal("")
                    .append(Component.literal("[" + source + "] ").withStyle(ChatFormatting.GRAY))
                    .append(
                            error
                                    ? Component.literal(message).withStyle(ChatFormatting.RED)
                                    : Component.literal(message));
            LocalPlayer player = minecraft.player;
            if (player != null) {
                player.sendSystemMessage(line);
            } else {
                SystemToast.addOrUpdate(
                        minecraft.gui.toastManager(), FEEDBACK, Component.literal(source), Component.literal(message));
            }
        });
    }

    /** Leaves the server or the single-player world right now. */
    public static void disconnect(String reason) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.getConnection().disconnect(Component.literal(reason));
        }
    }

    /**
     * Sends a packet the game already made (Blink re-orders). The event's raw carrier holds the
     * packet; anything else is dropped.
     */
    public static void sendPacket(PacketEvent packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(packet.raw() instanceof Packet<?> made)) {
            return;
        }
        player.connection.send(made);
    }

    // ---------------------------------------------------------------------------------------------
    // Hook entry points the vendor patches call (docs/meteor/PATCHES.md). Each returns the
    // decision: a null chat message or true means the game skips what it was about to do.
    // ---------------------------------------------------------------------------------------------

    /** While true, the outgoing-chat gate stands down: the resend's own send passes untouched. */
    private static boolean chatPassthrough;

    /** While true, the outgoing-command gate stands down: the resend's own send passes untouched. */
    private static boolean commandPassthrough;

    /**
     * Whether the outgoing-chat gate is armed: the module layer is up and this isn't the gate's
     * own resend. When false, {@code sendChat} runs the game's original path unchanged.
     */
    public static boolean chatGate() {
        return !chatPassthrough && IncariModules.current() != null;
    }

    /**
     * Whether the outgoing-command gate is armed, same terms as the chat's: the game's command
     * send runs through the adapter while the module layer is up, so the dupers tutorials'
     * {@code /du <subcommand>} runs here instead of reaching the server.
     */
    public static boolean commandGate() {
        return !commandPassthrough && IncariModules.current() != null;
    }

    /**
     * The gated outgoing-command path: the mod's bare {@code /du} opens the meteor menu, a
     * {@code /du <subcommand>} runs as the port command its tutorial named, and everything else
     * resends through the game's own path with the gate down.
     */
    public static void commandSend(String command) {
        commandPassthrough = true;
        try {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return;
            }
            String slashed = "/" + command;
            if (meteorport.commands.Commands.isDupersOpen(slashed)) {
                IncariModules.openMeteorMenu(null);
                return;
            }
            String rewritten = meteorport.commands.Commands.dupersRewrite(slashed);
            if (rewritten != null) {
                String out = meteorport.commands.Commands.dispatchHook(rewritten, IncariModules.current());
                if (out != null) {
                    player.connection.sendChat(out);
                }
                return;
            }
            player.connection.sendCommand(command);
        } finally {
            commandPassthrough = false;
        }
    }

    /**
     * The gated outgoing-chat path: the {@code .} commands run first (a prefixed message is
     * never sent and never fires the channel, as in Meteor), then the {@code CHAT_SEND}
     * listeners may rewrite or cancel, and whatever survives goes out from here. The vendor
     * hook calls this and returns; the resend re-enters {@code sendChat} with the gate down.
     */
    public static void chatSend(String message) {
        ModuleSystem system = IncariModules.current();
        String out = message;
        if (system != null) {
            // DupersUnited's open command: bare /du opens its ClickGUI, the meteor menu here.
            if (meteorport.commands.Commands.isDupersOpen(out)) {
                IncariModules.openMeteorMenu(null);
                return;
            }
            // The mod's /du <subcommand> runs as its port command, the name the tutorial wrote.
            String rewritten = meteorport.commands.Commands.dupersRewrite(out);
            if (rewritten != null) {
                out = rewritten;
            }
            out = meteorport.commands.Commands.dispatchHook(out, system);
            if (out != null && system.events().count(Events.CHAT_SEND) > 0) {
                ChatCarrier carrier = ChatCarrier.INSTANCE.reset(out);
                if (system.events().fireChatSend(carrier.event)) {
                    out = null;
                } else {
                    out = carrier.event.message();
                }
            }
        }
        chatPassthrough = true;
        try {
            LocalPlayer player = Minecraft.getInstance().player;
            if (out != null && player != null) {
                player.connection.sendChat(out);
            }
        } finally {
            chatPassthrough = false;
        }
    }

    /** Hook ({@code ClientPacketListener.handleSystemMessage}): true stops the message. */
    public static boolean chatReceive(String text) {
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.CHAT_RECEIVE) == 0) {
            return false;
        }
        ChatCarrier carrier = ChatCarrier.INSTANCE.reset(text);
        return system.events().fireChatReceive(carrier.event);
    }

    /** Hook ({@code Connection.send}): true stops the packet. */
    public static boolean packetSend(Object packet) {
        if (sendingSilently) {
            return false;
        }
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.PACKET_SEND) == 0) {
            return false;
        }
        return system.events().firePacketSend(PacketCarrier.SEND.reset(packet));
    }

    /**
     * Hook ({@code KeyboardHandler.keyPress}): the mod's keybinds fire while a container screen
     * is open &mdash; its KeybindManager polls the raw keys during exactly those screens, text
     * boxes skipped &mdash; while the game's own key mappings count nothing with a screen open.
     * The press reaches the module's toggle keys through {@link GameKeys#screenKey}; everything
     * else (no screen, menus, typing) stays the game's own path.
     */
    public static void containerScreenKey(long handle, int action, KeyEvent event) {
        if (handle != Minecraft.getInstance().getWindow().handle()) {
            return;
        }
        Screen screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen)) {
            return;
        }
        if (screen.getFocused() instanceof EditBox editBox && editBox.canConsumeInput()) {
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox editBox && editBox.isFocused() && editBox.canConsumeInput()) {
                return;
            }
        }
        if (event.repeat()) {
            return;
        }
        GameKeys.screenKey(action, event.key());
    }

    /** Hook (the connection's receive path): true stops the packet. */
    public static boolean packetReceive(Object packet) {
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.PACKET_RECEIVE) == 0) {
            return false;
        }
        return system.events().firePacketReceive(PacketCarrier.RECEIVE.reset(packet));
    }

    /**
     * Hook ({@code Connection.exceptionCaught}): true swallows the throwable so the connection
     * lives on — Anti Packet Kick. Meteor's pass-through list stands: timeouts and the encoder's
     * skip exception are the connection dying for real, and are never swallowed.
     */
    public static boolean exceptionCaught(Throwable throwable) {
        String name = throwable.getClass().getName();
        if (name.endsWith("TimeoutException") || name.endsWith("SkipPacketEncoderException")) {
            return false;
        }
        ModuleSystem system = IncariModules.current();
        if (!(system != null
                && system.module("antipacketkick") instanceof meteorport.features.antipacketkick.AntiPacketKick anti
                && anti.catchingExceptions())) {
            return false;
        }
        if (anti.loggingExceptions()) {
            LOGGER.error("Caught exception: ", throwable);
        }
        return true;
    }

    /** Hook ({@code ClientPacketListener.handleCommandSuggestions}): the server's completion answer. */
    public static void suggestions(ClientboundCommandSuggestionsPacket packet) {
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.SUGGESTIONS) == 0) {
            return;
        }
        List<String> names = new ArrayList<>();
        for (ClientboundCommandSuggestionsPacket.Entry entry : packet.suggestions()) {
            names.add(entry.text());
        }
        SuggestionsCarrier.INSTANCE.event.reset(packet.id(), names);
        system.events().fireSuggestions(SuggestionsCarrier.INSTANCE.event);
    }

    /** Hook ({@code LivingEntity.travel}, local player only): true cancels this tick's movement. */
    public static boolean move(Object entity) {
        ModuleSystem system = IncariModules.current();
        if (!(entity instanceof LocalPlayer player)
                || system == null
                || system.events().count(Events.MOVE) == 0) {
            return false;
        }
        Vec3 motion = player.getDeltaMovement();
        MoveCarrier carrier = MoveCarrier.INSTANCE.reset(player, motion.x, motion.y, motion.z, player.onGround());
        if (system.events().fireMove(carrier.move)) {
            return true;
        }
        player.setDeltaMovement(carrier.move.x(), carrier.move.y(), carrier.move.z());
        return false;
    }

    /** Hook ({@code handleSetEntityMotion}, local player only): true cancels the push. */
    public static boolean knockbackMotion(Object packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        ModuleSystem system = IncariModules.current();
        if (!(packet instanceof net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket motion)
                || player == null
                || motion.id() != player.getId()
                || system == null
                || system.events().count(Events.KNOCKBACK) == 0) {
            return false;
        }
        KnockbackCarrier carrier =
                KnockbackCarrier.INSTANCE.reset(player, motion.movement().x, motion.movement().y, motion.movement().z);
        if (system.events().fireKnockback(carrier.knockback)) {
            return true;
        }
        player.push(carrier.knockback.x(), carrier.knockback.y(), carrier.knockback.z());
        return false;
    }

    /** Hook ({@code MultiPlayerGameMode.continueDestroyBlock}): true cancels the break. */
    public static boolean blockBreak(BlockPos pos) {
        ModuleSystem system = IncariModules.current();
        if (system == null || system.events().count(Events.BLOCK_BREAK) == 0) {
            return false;
        }
        Level level = Minecraft.getInstance().level;
        String blockName = "";
        if (level != null) {
            BlockStateView state = WORLD.block(pos.getX(), pos.getY(), pos.getZ());
            blockName = state.id();
        }
        return system.events().fireBlockBreak(BlockBreakCarrier.INSTANCE.reset(pos, blockName).break_);
    }

    // ---------------------------------------------------------------------------------------------
    // The reused carriers and views.
    // ---------------------------------------------------------------------------------------------

    /** One ChatEvent the channel reuses each fire. */
    private static final class ChatCarrier {
        static final ChatCarrier INSTANCE = new ChatCarrier();
        final incari.framework.event.ChatEvent event = new incari.framework.event.ChatEvent();

        ChatCarrier reset(String message) {
            event.reset(message);
            return this;
        }
    }

    /** One PlayerMove the channel reuses each fire. */
    private static final class MoveCarrier {
        static final MoveCarrier INSTANCE = new MoveCarrier();
        final incari.framework.event.PlayerMove move = new incari.framework.event.PlayerMove();
        private @Nullable LocalPlayer player;

        MoveCarrier reset(LocalPlayer player, double x, double y, double z, boolean onGround) {
            this.player = player;
            move.reset(x, y, z, onGround);
            return this;
        }
    }

    /** One PacketEvent per direction, reused every packet. */
    private static final class PacketCarrier {
        static final PacketCarrier SEND = new PacketCarrier();
        static final PacketCarrier RECEIVE = new PacketCarrier();
        final PacketEvent event = new PacketEvent();

        PacketEvent reset(Object packet) {
            // The name without the package, the contract PacketEvent documents (e.g.
            // ServerboundMovePlayerPacket$Pos): modules match on it with startsWith/equals
            // against the bare class name. getName()'s package-qualified form made every
            // such match dead; getSimpleName() would lose the enclosing class of the
            // nested kinds (just "Pos"), so the package is cut off the binary name instead.
            String name = packet.getClass().getName();
            event.reset(name.substring(name.lastIndexOf('.') + 1), packet);
            return event;
        }
    }

    /** One Suggestions answer the channel reuses each fire. */
    private static final class SuggestionsCarrier {
        static final SuggestionsCarrier INSTANCE = new SuggestionsCarrier();
        final SuggestionsEvent event = new SuggestionsEvent();
    }

    /** One Knockback the channel reuses each fire. */
    private static final class KnockbackCarrier {
        static final KnockbackCarrier INSTANCE = new KnockbackCarrier();
        final incari.framework.event.Knockback knockback = new incari.framework.event.Knockback();
        private @Nullable LocalPlayer player;

        KnockbackCarrier reset(LocalPlayer player, double x, double y, double z) {
            this.player = player;
            knockback.reset(x, y, z);
            return this;
        }
    }

    /** One BlockBreak the channel reuses each fire. */
    private static final class BlockBreakCarrier {
        static final BlockBreakCarrier INSTANCE = new BlockBreakCarrier();
        final incari.framework.event.BlockBreak break_ = new incari.framework.event.BlockBreak();

        BlockBreakCarrier reset(BlockPos pos, String blockName) {
            break_.reset(pos.getX(), pos.getY(), pos.getZ(), blockName, 0.0f);
            return this;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // The views.
    // ---------------------------------------------------------------------------------------------

    /** The local player, on the game's own fields. */
    static final class Self implements SelfView {

        @Override
        public double x() {
            return player().getX();
        }

        @Override
        public double y() {
            return player().getY();
        }

        @Override
        public double z() {
            return player().getZ();
        }

        @Override
        public double velX() {
            return player().getDeltaMovement().x;
        }

        @Override
        public double velY() {
            return player().getDeltaMovement().y;
        }

        @Override
        public double velZ() {
            return player().getDeltaMovement().z;
        }

        @Override
        public void setVel(double x, double y, double z) {
            player().setDeltaMovement(new Vec3(x, y, z));
        }

        @Override
        public void setY(double y) {
            Vec3 motion = player().getDeltaMovement();
            player().setDeltaMovement(new Vec3(motion.x, y, motion.z));
        }

        @Override
        public void teleport(double x, double y, double z) {
            player().setPos(x, y, z);
        }

        @Override
        public void addVel(double x, double y, double z) {
            player().push(new Vec3(x, y, z));
        }

        @Override
        public float yaw() {
            return player().getYRot();
        }

        @Override
        public float pitch() {
            return player().getXRot();
        }

        @Override
        public void setRotation(float yaw, float pitch) {
            player().setYRot(yaw);
            player().setXRot(pitch);
        }

        @Override
        public double eyeY() {
            return player().getEyeY();
        }

        @Override
        public float health() {
            return player().getHealth();
        }

        @Override
        public float absorption() {
            return player().getAbsorptionAmount();
        }

        @Override
        public int food() {
            return player().getFoodData().getFoodLevel();
        }

        @Override
        public float saturation() {
            return player().getFoodData().getSaturationLevel();
        }

        @Override
        public int air() {
            return player().getAirSupply();
        }

        @Override
        public boolean onGround() {
            return player().onGround();
        }

        @Override
        public boolean sprinting() {
            return player().isSprinting();
        }

        @Override
        public boolean sneaking() {
            return player().isShiftKeyDown();
        }

        @Override
        public boolean usingItem() {
            return player().isUsingItem();
        }

        @Override
        public boolean dead() {
            return player().isDeadOrDying();
        }

        @Override
        public boolean touchingWater() {
            return player().isInWater();
        }

        @Override
        public boolean touchingLava() {
            return player().isInLava();
        }

        @Override
        public boolean climbing() {
            return player().onClimbable();
        }

        @Override
        public float fallDistance() {
            return (float) player().fallDistance;
        }

        @Override
        public void setFallDistance(float fallDistance) {
            player().fallDistance = fallDistance;
        }

        @Override
        public void setSprinting(boolean sprinting) {
            player().setSprinting(sprinting);
        }

        @Override
        public void setSneaking(boolean sneaking) {
            player().setShiftKeyDown(sneaking);
        }

        @Override
        public void jump() {
            player().jumpFromGround();
        }

        @Override
        public String gameMode() {
            var mode = Minecraft.getInstance().gameMode;
            return mode == null ? "survival" : mode.getPlayerMode().toString().toLowerCase();
        }

        @Override
        public int selectedSlot() {
            return player().getInventory().getSelectedSlot();
        }

        @Override
        public void setSelectedSlot(int index) {
            player().getInventory().setSelectedSlot(index);
        }

        @Override
        public SlotView slot(int index) {
            Inventory inventory = player().getInventory();
            return Slot.of(
                    index >= 0 && index < inventory.getContainerSize() ? inventory.getItem(index) : ItemStack.EMPTY);
        }

        @Override
        public void swapSlots(int a, int b) {
            Inventory inventory = player().getInventory();
            ItemStack from = inventory.getItem(a);
            inventory.setItem(a, inventory.getItem(b));
            inventory.setItem(b, from);
        }

        @Override
        public void dropSlot(int index, boolean all) {
            Inventory inventory = player().getInventory();
            ItemStack stack = inventory.getItem(index);
            if (stack.isEmpty()) {
                return;
            }
            int count = all ? stack.getCount() : 1;
            player().drop(stack.split(count), false, Prediction.PREDICTED);
            if (stack.isEmpty()) {
                inventory.setItem(index, ItemStack.EMPTY);
            }
        }

        @Override
        public String heldItemId() {
            return id(player().getMainHandItem());
        }

        @Override
        public void swingHand(boolean offhand) {
            player().swing(
                            offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                            SwingAnimation.DEFAULT,
                            false);
        }

        @Override
        public boolean attack(int entityId) {
            Entity target = Minecraft.getInstance().level != null
                    ? Minecraft.getInstance().level.getEntity(entityId)
                    : null;
            LocalPlayer player = player();
            var mode = Minecraft.getInstance().gameMode;
            if (target == null || mode == null) {
                return false;
            }
            mode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            return true;
        }

        @Override
        public boolean useItem() {
            var mode = Minecraft.getInstance().gameMode;
            return mode != null
                    && mode.useItem(player(), InteractionHand.MAIN_HAND).consumesAction();
        }

        @Override
        public boolean useBlock(int x, int y, int z, String face, boolean sneak) {
            var mode = Minecraft.getInstance().gameMode;
            Level level = Minecraft.getInstance().level;
            if (mode == null || level == null) {
                return false;
            }
            Direction direction = "up".equals(face)
                    ? Direction.UP
                    : "down".equals(face)
                            ? Direction.DOWN
                            : "north".equals(face)
                                    ? Direction.NORTH
                                    : "south".equals(face)
                                            ? Direction.SOUTH
                                            : "west".equals(face)
                                                    ? Direction.WEST
                                                    : "east".equals(face) ? Direction.EAST : null;
            if (direction == null) {
                return false;
            }
            BlockPos pos = new BlockPos(x, y, z);
            Vec3 hit = new Vec3(
                    pos.getX() + 0.5 + direction.getStepX() * 0.5,
                    pos.getY() + 0.5 + direction.getStepY() * 0.5,
                    pos.getZ() + 0.5 + direction.getStepZ() * 0.5);
            InteractionResult result =
                    mode.useItemOn(player(), InteractionHand.MAIN_HAND, new BlockHitResult(hit, direction, pos, false));
            if (result.consumesAction()) {
                player().swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                return true;
            }
            return mode.useItem(player(), InteractionHand.MAIN_HAND).consumesAction();
        }

        @Override
        public HitView raycast(double maxDistance) {
            LocalPlayer player = player();
            Vec3 eye = new Vec3(player.getX(), player.getEyeY(), player.getZ());
            Vec3 look = player.getViewVector(1.0f);
            return WORLD.raycast(eye.x, eye.y, eye.z, look.x, look.y, look.z, maxDistance);
        }

        @Override
        public void respawn() {
            player().respawn();
        }

        @Override
        public String openScreen() {
            var screen = Minecraft.getInstance().gui.screen();
            if (screen == null) {
                return "";
            }
            String name = screen.getClass().getSimpleName();
            return name.endsWith("Screen") && name.length() > "Screen".length()
                    ? name.substring(0, name.length() - "Screen".length())
                    : name;
        }

        @Override
        public void closeScreen() {
            player().closeContainer();
        }

        @Override
        public int ping() {
            var connection = Minecraft.getInstance().getConnection();
            LocalPlayer player = player();
            if (connection == null) {
                return 0;
            }
            var info = connection.getPlayerInfo(player.getUUID());
            return info == null ? 0 : info.getLatency();
        }

        @Override
        public String name() {
            return player().getGameProfile().name();
        }

        private LocalPlayer player() {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                throw new IllegalStateException("no player");
            }
            return player;
        }
    }

    /** The client world's blocks and sight lines. */
    static final class World implements WorldView {

        @Override
        public String dimension() {
            ClientLevel level = level();
            return level.dimension().identifier().toString();
        }

        @Override
        public long timeOfDay() {
            return level().getDefaultClockTime();
        }

        @Override
        public String difficulty() {
            var difficulty = level().getDifficulty();
            return difficulty.toString().toLowerCase();
        }

        @Override
        public int buildHeight() {
            return level().getMaxY();
        }

        @Override
        public boolean isLoaded(int x, int z) {
            return level().hasChunk(x >> 4, z >> 4);
        }

        @Override
        public BlockStateView block(int x, int y, int z) {
            ClientLevel level = level();
            if (y < level.getMinY() || y >= level.getMaxY()) {
                return AIR;
            }
            return new BlockState(level.getBlockState(new BlockPos(x, y, z)));
        }

        @Override
        public BlockStateView block(double x, double y, double z) {
            return block((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        }

        @Override
        public HitView raycast(
                double x, double y, double z, double dirX, double dirY, double dirZ, double maxDistance) {
            ClientLevel level = level();
            Vec3 from = new Vec3(x, y, z);
            Vec3 to = from.add(new Vec3(dirX, dirY, dirZ).normalize().scale(maxDistance));
            ClipContext context =
                    new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player());
            BlockHitResult blockHit = level.clip(context);
            double blockDist = blockHit.getType() == HitResult.Type.MISS
                    ? Double.MAX_VALUE
                    : blockHit.getLocation().distanceTo(from);
            Entity entityHit = null;
            Vec3 entityLoc = null;
            double entityDist = Double.MAX_VALUE;
            for (Entity entity : level.entitiesForRendering()) {
                if (entity.isSpectator() || entity == Minecraft.getInstance().player) {
                    continue;
                }
                double dist = entity.getBoundingBox()
                        .inflate(0.1)
                        .clip(from, to)
                        .map(vec -> vec.distanceTo(from))
                        .orElse(Double.MAX_VALUE);
                if (dist < entityDist) {
                    entityDist = dist;
                    entityHit = entity;
                    entityLoc = dist == Double.MAX_VALUE
                            ? null
                            : entity.getBoundingBox()
                                    .inflate(0.1)
                                    .clip(from, to)
                                    .orElse(from);
                }
            }
            if (entityHit != null && entityDist < blockDist) {
                ENTITY_HIT.fill(entityHit, entityLoc == null ? from : entityLoc);
                return ENTITY_HIT;
            }
            if (blockHit.getType() == HitResult.Type.MISS) {
                MISS.fill(to);
                return MISS;
            }
            BLOCK_HIT.fill(blockHit);
            return BLOCK_HIT;
        }

        private LocalPlayer player() {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                throw new IllegalStateException("no player");
            }
            return player;
        }

        private ClientLevel level() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                throw new IllegalStateException("no world");
            }
            return level;
        }
    }

    /** One block's state, read through at call time. */
    private static final class BlockState implements BlockStateView {

        private final net.minecraft.world.level.block.state.@Nullable BlockState state;

        BlockState(net.minecraft.world.level.block.state.@Nullable BlockState state) {
            this.state = state;
        }

        @Override
        public String id() {
            return state == null
                    ? "minecraft:air"
                    : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        }

        @Override
        public boolean isAir() {
            return state == null || state.isAir();
        }

        @Override
        public boolean isLiquid() {
            return state != null && !state.getFluidState().isEmpty();
        }

        @Override
        @SuppressWarnings("deprecation") // The game deprecated isSolid without a replacement for
        // the view's contract - it fully blocks movement - and the collision-shape check needs a
        // position the view doesn't carry.
        public boolean isSolid() {
            return state != null && state.isSolid();
        }

        @Override
        public boolean isFullCube() {
            ClientLevel level = Minecraft.getInstance().level;
            // No world loaded: the view has nothing to read through, so not a full cube.
            return state != null && level != null && state.isCollisionShapeFullBlock(level, BlockPos.ZERO);
        }

        @Override
        public float hardness() {
            ClientLevel level = Minecraft.getInstance().level;
            // No world loaded: the view has nothing to read through, so no hardness.
            return state == null || level == null ? 0.0f : state.getDestroySpeed(level, BlockPos.ZERO);
        }

        @Override
        public String blockEntity() {
            // Only a block that actually carries a block entity answers; StorageESP's family
            // matching reads the id's tail (chest, shulker_box, bookshelf...), so the block's
            // own registry id is the right shape, "" for plain blocks.
            return state != null && state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock
                    ? BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()
                    : "";
        }

        @Override
        public boolean isReplaceable() {
            return state != null && state.canBeReplaced();
        }
    }

    /** One entity's snapshot, filled per tick. */
    private static final class EntitySnapshot implements EntityView {

        private final EntitySnapshotFields fields = new EntitySnapshotFields();

        void fill(Entity entity) {
            fields.fill(entity);
        }

        @Override
        public int id() {
            return fields.id;
        }

        @Override
        public String type() {
            return fields.type;
        }

        @Override
        public String name() {
            return fields.name;
        }

        @Override
        public double x() {
            return fields.x;
        }

        @Override
        public double y() {
            return fields.y;
        }

        @Override
        public double z() {
            return fields.z;
        }

        @Override
        public double velX() {
            return fields.velX;
        }

        @Override
        public double velY() {
            return fields.velY;
        }

        @Override
        public double velZ() {
            return fields.velZ;
        }

        @Override
        public float yaw() {
            return fields.yaw;
        }

        @Override
        public float pitch() {
            return fields.pitch;
        }

        @Override
        public float health() {
            return fields.health;
        }

        @Override
        public float maxHealth() {
            return fields.maxHealth;
        }

        @Override
        public float absorption() {
            return fields.absorption;
        }

        @Override
        public boolean onGround() {
            return fields.onGround;
        }

        @Override
        public boolean sneaking() {
            return fields.sneaking;
        }

        @Override
        public boolean sprinting() {
            return fields.sprinting;
        }

        @Override
        public boolean dead() {
            return fields.dead;
        }

        @Override
        public boolean invisible() {
            return fields.invisible;
        }

        @Override
        public boolean onFire() {
            return fields.onFire;
        }

        @Override
        public boolean isPlayer() {
            return fields.isPlayer;
        }

        @Override
        public boolean isLiving() {
            return fields.isLiving;
        }

        @Override
        public boolean isHostile() {
            return fields.isHostile;
        }

        @Override
        public boolean isPassive() {
            return fields.isPassive;
        }

        @Override
        public boolean isProjectile() {
            return fields.isProjectile;
        }

        @Override
        public boolean isArmorStand() {
            return fields.isArmorStand;
        }

        @Override
        public int ageTicks() {
            return fields.ageTicks;
        }

        @Override
        public String heldItemId() {
            return fields.heldItemId;
        }

        @Override
        public double eyeHeight() {
            return fields.eyeHeight;
        }

        @Override
        public double boxWidth() {
            return fields.boxWidth;
        }

        @Override
        public double distanceTo(double x, double y, double z) {
            double dx = fields.x - x;
            double dy = fields.y - y;
            double dz = fields.z - z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        @Override
        public double distanceTo(EntityView other) {
            return distanceTo(other.x(), other.y(), other.z());
        }
    }

    /** The snapshot's fields, filled from the game's entity. */
    private static final class EntitySnapshotFields {
        int id;
        String type = "";
        String name = "";
        double x;
        double y;
        double z;
        double velX;
        double velY;
        double velZ;
        float yaw;
        float pitch;
        float health;
        float maxHealth;
        float absorption;
        boolean onGround;
        boolean sneaking;
        boolean sprinting;
        boolean dead;
        boolean invisible;
        boolean onFire;
        boolean isPlayer;
        boolean isLiving;
        boolean isHostile;
        boolean isPassive;
        boolean isProjectile;
        boolean isArmorStand;
        int ageTicks;
        String heldItemId = "";
        double eyeHeight;
        double boxWidth;

        void fill(Entity entity) {
            id = entity.getId();
            type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            name = entity.getName().getString();
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
            Vec3 motion = entity.getDeltaMovement();
            velX = motion.x;
            velY = motion.y;
            velZ = motion.z;
            yaw = entity.getYRot();
            pitch = entity.getXRot();
            dead = entity.isRemoved();
            invisible = entity.isInvisible();
            onFire = entity.isOnFire();
            isPlayer = entity instanceof Player;
            isLiving = entity instanceof LivingEntity;
            isHostile = entity instanceof Monster;
            isPassive = entity instanceof Animal;
            isProjectile = entity instanceof Projectile;
            isArmorStand = entity instanceof ArmorStand;
            ageTicks = entity.tickCount;
            eyeHeight = entity.getEyeHeight();
            boxWidth = entity.getBbWidth() / 2.0;
            onGround = entity.onGround();
            sneaking = entity.isShiftKeyDown();
            sprinting = entity.isSprinting();
            if (entity instanceof LivingEntity living) {
                health = living.getHealth();
                maxHealth = living.getMaxHealth();
                absorption = living.getAbsorptionAmount();
                ItemStack hand = living.getMainHandItem();
                heldItemId = id(hand);
            }
        }
    }

    /** A slot's contents at read time. */
    private static final class Slot implements SlotView {

        private final ItemStack stack;

        Slot(ItemStack stack) {
            this.stack = stack;
        }

        static Slot of(ItemStack stack) {
            return new Slot(stack);
        }

        @Override
        public boolean empty() {
            return stack.isEmpty();
        }

        @Override
        public String itemId() {
            return id(stack);
        }

        @Override
        public int count() {
            return stack.getCount();
        }

        @Override
        public int maxDurability() {
            return stack.getMaxDamage();
        }

        @Override
        public int damage() {
            return stack.getDamageValue();
        }

        @Override
        public String enchantments() {
            // The SlotView contract: "minecraft:mending=1,minecraft:unbreaking=3", "" when none.
            // Read off the stack's own components (per-stack), not the item's defaults.
            if (stack.isEmpty()) {
                return "";
            }
            net.minecraft.world.item.enchantment.ItemEnchantments ench = stack.getComponents()
                    .getOrDefault(
                            net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                            net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
            if (ench.isEmpty()) {
                return "";
            }
            StringBuilder names = new StringBuilder();
            for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder : ench.keySet()) {
                if (!names.isEmpty()) {
                    names.append(',');
                }
                // The registry key carries the id: the vendor tree answers ResourceKey#identifier
                // (Util.getRegisteredName's other half), so no BuiltInRegistries field needed.
                names.append(holder.unwrapKey()
                                .map(key -> key.identifier().toString())
                                .orElse(""))
                        .append('=')
                        .append(ench.getLevel(holder));
            }
            return names.toString();
        }

        @Override
        public boolean isFood() {
            return stack.getItem().components().has(net.minecraft.core.component.DataComponents.FOOD);
        }

        @Override
        public boolean isArmor() {
            return false;
        }

        @Override
        public boolean isTotem() {
            return stack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
        }
    }

    /** A block the ray met. */
    private static final class BlockHit implements HitView {

        private BlockHitResult hit = new BlockHitResult(Vec3.ZERO, Direction.UP, BlockPos.ZERO, false);

        void fill(BlockHitResult result) {
            hit = result;
        }

        @Override
        public String kind() {
            return "block";
        }

        @Override
        public double x() {
            return hit.getLocation().x;
        }

        @Override
        public double y() {
            return hit.getLocation().y;
        }

        @Override
        public double z() {
            return hit.getLocation().z;
        }

        @Override
        public int blockX() {
            return hit.getBlockPos().getX();
        }

        @Override
        public int blockY() {
            return hit.getBlockPos().getY();
        }

        @Override
        public int blockZ() {
            return hit.getBlockPos().getZ();
        }

        @Override
        public String face() {
            return hit.getDirection().getName();
        }

        @Override
        public int entityId() {
            return -1;
        }
    }

    /** An entity the ray met. */
    private static final class EntityHit implements HitView {

        private final EntitySnapshotFields fields = new EntitySnapshotFields();
        private double x;
        private double y;
        private double z;

        void fill(Entity entity, Vec3 location) {
            fields.fill(entity);
            x = location.x;
            y = location.y;
            z = location.z;
        }

        @Override
        public String kind() {
            return "entity";
        }

        @Override
        public double x() {
            return x;
        }

        @Override
        public double y() {
            return y;
        }

        @Override
        public double z() {
            return z;
        }

        @Override
        public int blockX() {
            return Integer.MIN_VALUE;
        }

        @Override
        public int blockY() {
            return Integer.MIN_VALUE;
        }

        @Override
        public int blockZ() {
            return Integer.MIN_VALUE;
        }

        @Override
        public String face() {
            return "";
        }

        @Override
        public int entityId() {
            return fields.id;
        }
    }

    /** Nothing met. */
    private static final class Miss implements HitView {

        private double x;
        private double y;
        private double z;

        void fill(Vec3 end) {
            x = end.x;
            y = end.y;
            z = end.z;
        }

        @Override
        public String kind() {
            return "miss";
        }

        @Override
        public double x() {
            return x;
        }

        @Override
        public double y() {
            return y;
        }

        @Override
        public double z() {
            return z;
        }

        @Override
        public int blockX() {
            return Integer.MIN_VALUE;
        }

        @Override
        public int blockY() {
            return Integer.MIN_VALUE;
        }

        @Override
        public int blockZ() {
            return Integer.MIN_VALUE;
        }

        @Override
        public String face() {
            return "";
        }

        @Override
        public int entityId() {
            return -1;
        }
    }

    /** The item's registry id, or "" for air. */
    private static String id(ItemStack stack) {
        return stack.isEmpty()
                ? ""
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
