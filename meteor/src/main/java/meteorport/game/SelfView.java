package meteorport.game;

/**
 * The local player as the port's modules see it: positions, motion, inventory, and the actions
 * combat modules make (attack, use, place). The adapter implements it over the game's own classes;
 * the hooks are listed in docs/meteor/PATCHES.md.
 */
public interface SelfView {

    double x();

    double y();

    double z();

    double velX();

    double velY();

    double velZ();

    /** Replaces the whole motion for this tick (Flight, Speed). */
    void setVel(double x, double y, double z);

    /** Keeps the horizontal motion and sets the vertical (Jesus, NoFall). */
    void setY(double y);

    /** Moves the player to a position (vclip, hclip): the next movement packet carries it. */
    void teleport(double x, double y, double z);

    /** Adds to the motion (Criticals' hop, Speed's burst). */
    void addVel(double x, double y, double z);

    /** The direction the player faces, as the game tracks it. */
    float yaw();

    float pitch();

    /** Turns the player's view right now (AimAssist). */
    void setRotation(float yaw, float pitch);

    /** The player's eye height, an absolute Y (the game's {@code getEyeY()}, eyes above the world, not above the feet). */
    double eyeY();

    float health();

    float absorption();

    int food();

    float saturation();

    /** The breath left, in ticks; the max when out of water. */
    int air();

    boolean onGround();

    boolean sprinting();

    boolean sneaking();

    /** Whether the player is actively using an item (eating, drawing a bow, blocking). */
    boolean usingItem();

    boolean dead();

    boolean touchingWater();

    boolean touchingLava();

    boolean climbing();

    float fallDistance();

    /** Resets the fall the server counts (NoFall). */
    void setFallDistance(float fallDistance);

    void setSprinting(boolean sprinting);

    void setSneaking(boolean sneaking);

    /** Jumps once, as pressing the jump key would. */
    void jump();

    /** {@code survival}, {@code creative}, {@code adventure} or {@code spectator}. */
    String gameMode();

    /** The hotbar slot the client uses, 0 to 8. */
    int selectedSlot();

    void setSelectedSlot(int index);

    /** A slot's contents: 0-8 hotbar, 9-35 main inventory, 36-39 armor, 40 offhand. */
    SlotView slot(int index);

    /** Swaps two slots' contents (Auto Totem, inventory managers). */
    void swapSlots(int a, int b);

    /** Drops a slot's contents (Chest Stealer, inventory cleaners). */
    void dropSlot(int index, boolean all);

    /** The id of the item in the used hand, or {@code ""}. */
    String heldItemId();

    /** Swings the hand the player sees swing. */
    void swingHand(boolean offhand);

    /** Attacks the entity (swing and the game's attack), or false when the game refused. */
    boolean attack(int entityId);

    /** Uses the held item in air (eating, throwing, right-click), or false. */
    boolean useItem();

    /**
     * Uses or places against a block's face, or false. {@code face} is one of {@code up}, {@code
     * down}, {@code north}, {@code south}, {@code west}, {@code east}.
     */
    boolean useBlock(int x, int y, int z, String face, boolean sneak);

    /** What the eyes see first within {@code maxDistance}, or a miss. */
    HitView raycast(double maxDistance);

    /** Leaves the death screen. */
    void respawn();

    /** The screen the player has open, or {@code ""} for the game window itself. */
    String openScreen();

    /** Closes a screen the player has open (Chest Stealer). */
    void closeScreen();

    /** The server-reported ping in milliseconds, 0 when unknown. */
    int ping();

    /** The player's session name, as the server sees it (Name Changer, the "you" messages). */
    String name();
}
