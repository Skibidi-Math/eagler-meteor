package incari.framework.event;

/**
 * The events a module can listen to. Each is fired on the game thread by one hook in the game.
 *
 * <p>Events are in the game's terms but carry no game types: what a listener gets is defined here
 * and filled in by {@code :client}. A new event comes with the first module that needs it, with
 * its hook (ADR 0046 lists what's planned).
 */
public final class Events {

    /** Once a client tick (20 a second), in or out of a world, before the game reads its keybinds. */
    public static final Channel<TickListener> TICK = new Channel<>(0, "tick");

    /**
     * Once a tick while the player is in a world, after the game reads the movement keys and before
     * the player moves: listeners may change what the keys say ({@link MovementInput}).
     */
    public static final Channel<MovementListener> MOVEMENT = new Channel<>(1, "movement");

    /** When the player arrives in a world: a server's, or singleplayer's. */
    public static final Channel<JoinListener> JOIN = new Channel<>(2, "join");

    /** When the player leaves a world (to the title screen or another server). */
    public static final Channel<LeaveListener> LEAVE = new Channel<>(3, "leave");

    /**
     * Each frame the fire overlay is drawn (the player burning, in first person), before it's
     * drawn: listeners may move it ({@link FireOverlay}). Render thread.
     */
    public static final Channel<FireOverlayListener> FIRE_OVERLAY = new Channel<>(4, "fire-overlay");

    /**
     * Each frame with the HUD shown, before the game's HUD and with the crosshair: listeners draw
     * what follows the world on screen (a waypoint's label) on a {@link
     * incari.framework.hud.WorldOverlay}. Drawn every frame, not with the HUD's refreshes. Render
     * thread; a hot path.
     */
    public static final Channel<OverlayListener> OVERLAY = new Channel<>(5, "overlay");

    /**
     * Each frame the world is drawn, while it's put together: listeners add to it (a waypoint's
     * beam) on a {@link incari.framework.hud.WorldCanvas}. Render thread; a hot path.
     */
    public static final Channel<WorldListener> WORLD = new Channel<>(6, "world");

    /**
     * When a mouse button goes down over the game with no screen open (CPS counts them). Game
     * thread, as the press arrives.
     */
    public static final Channel<ClickListener> CLICK = new Channel<>(7, "click");

    /** When the player attacks an entity: how far the hit reached (Reach Display). Game thread. */
    public static final Channel<AttackListener> ATTACK = new Channel<>(8, "attack");

    /**
     * Each frame the game would draw its crosshair (first person, the HUD shown): listeners draw
     * their own ({@link Crosshair}); while anyone listens, the game's isn't drawn. Render thread; a
     * hot path.
     */
    public static final Channel<CrosshairListener> CROSSHAIR = new Channel<>(9, "crosshair");

    /**
     * When the mouse turns the view over the world: a listener may take the turn ({@link Turn}).
     * Game thread, as the mouse moves.
     */
    public static final Channel<TurnListener> TURN = new Channel<>(10, "turn");

    /**
     * Each frame the camera is placed: listeners may turn it without turning the player ({@link
     * CameraAngles}). Render thread; a hot path.
     */
    public static final Channel<CameraListener> CAMERA = new Channel<>(11, "camera");

    /**
     * Each frame, for each hand, before its item is drawn in first person: listeners say how
     * ({@link HeldItem}). Render thread; a hot path.
     */
    public static final Channel<HeldItemListener> HELD_ITEM = new Channel<>(12, "held-item");

    /**
     * When the tooltip of an item holding others (a shulker box) is made: listeners may show the
     * contents as a grid ({@link ContainerTooltip}). Render thread, as the pointer hovers.
     */
    public static final Channel<ContainerTooltipListener> CONTAINER_TOOLTIP = new Channel<>(13, "container-tooltip");

    /** When a screenshot (F2) has been saved. Game thread. */
    public static final Channel<ScreenshotListener> SCREENSHOT = new Channel<>(14, "screenshot");

    /**
     * When an entity the player hit in the last few seconds dies (Hit Effects' kill effect). Game
     * thread, on the tick the client sees it die.
     */
    public static final Channel<KillListener> KILL = new Channel<>(15, "kill");

    /**
     * When the left mouse button goes down over a container screen, and as the pointer moves while
     * it's held: listeners may quick-move the slot under it ({@link SlotSweep}). Game thread, as the
     * mouse moves.
     */
    public static final Channel<SlotSweepListener> SLOT_SWEEP = new Channel<>(16, "slot-sweep");

    // Meteor port events (docs/meteor/): each is fired by one hook in :client, added with the
    // first module that needs it, in the same terms as the events above.

    /**
     * When the game is about to send a packet to the server: listeners may cancel it
     * ({@link PacketEvent}). Game thread, from the connection's flush.
     */
    public static final Channel<PacketListener> PACKET_SEND = new Channel<>(17, "packet-send");

    /** When a packet arrives from the server: listeners may cancel it ({@link PacketEvent}). */
    public static final Channel<PacketListener> PACKET_RECEIVE = new Channel<>(18, "packet-receive");

    /**
     * Once a physics step while in a world, before the player's movement applies: listeners may
     * change or cancel the velocity ({@link PlayerMove}). Game thread, on the tick.
     */
    public static final Channel<MoveListener> MOVE = new Channel<>(19, "move");

    /**
     * When the server pushes the player's motion (knockback, explosions): listeners may change or
     * cancel it ({@link Knockback}). Game thread, as the packet is applied.
     */
    public static final Channel<KnockbackListener> KNOCKBACK = new Channel<>(20, "knockback");

    /** When a chat message arrives from the server: listeners may cancel or rewrite it ({@link ChatEvent}). */
    public static final Channel<ChatListener> CHAT_RECEIVE = new Channel<>(21, "chat-receive");

    /** When the player is about to send a chat message: listeners may cancel or rewrite it ({@link ChatEvent}). */
    public static final Channel<ChatListener> CHAT_SEND = new Channel<>(22, "chat-send");

    /**
     * When the player finishes or advances a block break: which block, how far along, and the
     * listener may cancel ({@link BlockBreak}). Game thread, on the tick.
     */
    public static final Channel<BlockBreakListener> BLOCK_BREAK = new Channel<>(23, "block-break");

    /**
     * The server's answer to a command-completion request the client sent ({@link
     * SuggestionsEvent}): the TabScan, the plugin scanner and the pay-all queue read it. Game
     * thread, as the packet is applied.
     */
    public static final Channel<SuggestionsListener> SUGGESTIONS = new Channel<>(24, "suggestions");

    static final int COUNT = 25;

    private Events() {}
}
