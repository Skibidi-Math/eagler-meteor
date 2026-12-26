package meteorport;

import incari.framework.event.PacketEvent;
import incari.framework.game.Game;
import java.util.List;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * The game as the port's modules see it: Meteor's {@code mc} surface on the framework's {@link
 * Game}. The client's adapter implements it; the hooks behind each method are listed in
 * docs/meteor/PATCHES.md. Every read is a cheap snapshot the module may keep for the tick.
 */
public interface MeteorGame extends Game {

    /** The local player, or {@code null} before a world is joined. */
    @Nullable
    SelfView self();

    /** The world the player is in, or {@code null} before a world is joined. (Named worldView: the framework's Game already has world(), the server's address.) */
    @Nullable
    WorldView worldView();

    /** Every entity the client knows about, as a fresh snapshot this tick. */
    List<EntityView> entities();

    /** The entity with this network id, or {@code null}. */
    @Nullable
    EntityView entity(int id);

    /** Sends a packet the game already made, bypassing the send event (Blink re-orders). */
    void sendPacket(PacketEvent packet);

    /**
     * Sends a packet the game already made without the port's listeners seeing it again
     * (Meteor's {@code sendSilently}): Blink's pulse release flushes what it already holds.
     */
    void sendPacketSilently(PacketEvent packet);

    /**
     * Prints a line in the chat HUD, Meteor's feedback channel: {@code [source] message}, the
     * bracket part grey. Nothing goes to the server and no toast shows.
     */
    void chatLine(String source, String message);

    /**
     * The same line as an error: the message in red, Meteor's {@code ChatUtils.error}. The two-arg
     * form stays for listeners that don't care about severity.
     */
    default void chatLine(String source, String message, boolean error) {
        chatLine(source, message);
    }

    /** Sends a chat message or command, exactly as the player typed it. */
    void sendChat(String message);

    /**
     * Sends a chat message past the port's own gate and listeners (the say command, Meteor's raw
     * {@code ServerboundChatPacket}): the message goes out verbatim, even when it starts with the
     * command prefix, and no {@code CHAT_SEND} fires.
     */
    void sendChatSilently(String message);

    /**
     * Sends the game's own player-action packet, the mine sequence (PacketMine, Meteor's
     * {@code ServerboundPlayerActionPacket}): {@code action} is {@code start}, {@code abort} or
     * {@code stop}; {@code face} is one of {@code down}, {@code up}, {@code north}, {@code south},
     * {@code west}, {@code east}.
     */
    void sendPlayerAction(String action, int x, int y, int z, String face);

    /**
     * Tells the server the selected hotbar slot changed without moving the client's own slot
     * (PacketMine's silent tool switch, Meteor's {@code ServerboundSetCarriedItemPacket}).
     */
    void sendCarriedItem(int slot);

    /**
     * Sets the game's field of view, 1 to 180 (the FOV command, Meteor's {@code fov}). Returns
     * whether the game accepted it (false before the options exist).
     */
    boolean setFov(int fov);

    /**
     * Changes the local player's gamemode client-side (the gamemode command, Meteor's
     * {@code gm}): survival, creative, adventure or spectator. Returns whether the name was one
     * of the four and the game's mode exists.
     */
    boolean setGamemode(String name);

    /** Leaves the server or world right now (Auto Log). */
    void disconnect(String reason);

    /** The current frame's partial tick, 0 to 1, for smoothing renders. */
    float tickDelta();

    /** Sends the dismount command to the server (the dismount command). */
    void dismount();

    /**
     * Puts an item in your hand, the game's creative give (the give command): the server takes
     * it only in creative mode. {@code itemId} carries or omits the {@code minecraft:} prefix.
     * Returns whether the item exists and the game could give it.
     */
    boolean giveCreative(String itemId, int count);

    /** The joined server's address, or {@code ""} in single-player (the server command). */
    String serverInfo();

    /**
     * Opens a module's settings screen (the settings command's no-value form). Returns whether a
     * module of that id exists.
     */
    boolean openModuleSettings(String moduleId);

    // ---------------------------------------------------------------------------------------------
    // The packet tools' fabrications (the packet tools round): each builds one packet the way the
    // named tool does and puts it straight on the connection, without the send event. Every
    // method returns false when there's no server to send on.
    // ---------------------------------------------------------------------------------------------

    /**
     * Asks the server for command completions (the TabScan, the plugin scanner, Meteor's
     * {@code ServerboundCommandSuggestionPacket}): {@code id} is the caller's tag echoed back in
     * the answer, {@code text} the partial command line ({@code "pay a"} asks who a {@code pay a}
     * could finish).
     */
    boolean sendCommandSuggestion(int id, String text);

    /**
     * Fabricates a container click (the click-slot command, the ClickSlot module, UI Utils'
     * fabricate packet, Meteor's {@code ServerboundContainerClickPacket}): a left-ish click on
     * {@code slot} of the open container. {@code action} is one of {@code pickup}, {@code
     * quick_move}, {@code swap}, {@code clone}, {@code throw}, {@code quick_craft}, {@code
     * pickup_all}; {@code button} the mouse button or number the action pairs with. {@code
     * syncId} or {@code revision} below 0 use the open menu's own values.
     */
    boolean sendClickSlot(int syncId, int revision, int slot, int button, String action);

    /**
     * Fabricates a container button click (the button command, UI Utils' fabricate packet,
     * Meteor's {@code ServerboundContainerButtonClickPacket}): the button the server's container
     * UI names, on the open menu.
     */
    boolean sendButtonClick(int buttonId);

    /**
     * Tells the server the open container closed while the client keeps it open (the desync
     * command, UI Utils' desync, Meteor's {@code ServerboundContainerClosePacket}).
     */
    boolean desyncScreen();

    /**
     * Closes the screen client-side and remembers its container so {@link #restoreGui()} brings
     * it back (the savegui command, the Save GUI keybind): no close packet reaches the server, so
     * the container stays live there. Returns false with no container screen open.
     */
    boolean saveGui();

    /**
     * Re-attaches the container {@link #saveGui()} remembered and reopens its screen (the
     * restoregui command, the Restore GUI keybind). Returns false when nothing was saved.
     */
    boolean restoreGui();

    /**
     * Removes the block the crosshair is over, client-side only (the ghost command, the Ghost
     * Blocks keybind, DupersUnited's {@code GhostBlock.deleteBlock}): the server never learns of
     * it, so it puts the block back on the next update. Returns whether a block was hit.
     */
    boolean ghostDelete();

    /**
     * Replaces the block the crosshair is over with {@code blockId}, client-side only (the
     * replace-block command). Returns whether the block was hit and the id known.
     */
    boolean ghostReplace(String blockId);

    /**
     * Puts every ghost change back, client-side only (the restore-ghosts command, the Revert GB
     * keybind). Returns how many blocks were restored.
     */
    int ghostRestore();

    /**
     * Sends a position packet with values no server accepts (the kick command's pos form,
     * DupersUnited's {@code /du kick pos}): NaN for the coordinates. Returns false with no
     * connection.
     */
    boolean sendInvalidPosition();

    /**
     * Sets the held hotbar slot's stack to {@code count} of {@code itemId}, client-side only
     * (the set-hand command, DupersUnited's {@code SetHand}): nothing is sent, so the server still
     * believes what it gave you, and the next server action rewrites the slot. Returns whether the
     * item was known and a world is joined.
     */
    boolean setHandItem(String itemId, int count);

    /**
     * The held item's data, as one line: the id, the count, and the item's component map (the nbt
     * command, DupersUnited's {@code /du nbt}, whose editor shows the same data). Empty with no
     * item in hand or no world joined.
     */
    String heldItemData();

    /**
     * Rebuilds the terrain's compiled meshes (the No Texture Rotations module, the mod's
     * {@code invalidateCompiledGeometry}), so position-based texture rotations re-evaluate. Nothing
     * happens with no world joined.
     */
    void refreshTerrain();

    /**
     * Draws every block's model from one fixed seed instead of its position's (the No Texture
     * Rotations module, the mod's constant 67L in place of {@code getSeed}): no rotation or plant
     * offset carries its position in it. The change shows once the terrain re-meshes &mdash; call
     * {@link #refreshTerrain()} after it, as the module does.
     */
    void setUniformBlockSeeds(boolean on);

    /**
     * Writes the book in the player's hand (the BookBot module, the mod's
     * {@code ServerboundEditBookPacket}): {@code pages} the book's pages so far &mdash; a
     * progressive list re-writes the book up to that page &mdash; and {@code title} null to keep
     * it a draft, or the title that signs it into a written book (the held copy gets the same
     * written content, the mod's preview). Returns false with no world joined.
     */
    boolean sendEditBook(int slot, List<String> pages, @Nullable String title);
}
