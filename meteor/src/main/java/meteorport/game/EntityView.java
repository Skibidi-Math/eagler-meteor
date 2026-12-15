package meteorport.game;

/**
 * One entity as the port's modules see it: a cheap snapshot of the fields combat and rendering
 * modules actually read. The adapter fills it; modules keep no reference past the tick.
 */
public interface EntityView {

    /** The entity's network id. */
    int id();

    /** The entity type's id, e.g. {@code minecraft:zombie}. */
    String type();

    /** The name it's shown as: a player's name, a nametag's text, an item's name. */
    String name();

    double x();

    double y();

    double z();

    double velX();

    double velY();

    double velZ();

    float yaw();

    float pitch();

    /** Living entities only: the health they have now, 0 for the others. */
    float health();

    /** Living entities only: the health they start with, 0 for the others. */
    float maxHealth();

    /** Living entities only: the absorption hearts they hold, 0 for the others. */
    float absorption();

    boolean onGround();

    boolean sneaking();

    boolean sprinting();

    /** Whether the client has seen the entity die. */
    boolean dead();

    boolean invisible();

    boolean onFire();

    boolean isPlayer();

    boolean isLiving();

    /** Whether the type is one of the vanilla monsters. */
    boolean isHostile();

    /** Whether the type is one of the vanilla animals. */
    boolean isPassive();

    /** Whether the type is a projectile (arrow, trident, snowball...). */
    boolean isProjectile();

    /** Whether the type is an armor stand. */
    boolean isArmorStand();

    /** How long the client has known this entity, in ticks. */
    int ageTicks();

    /** The id of the main-hand item, or {@code ""}. */
    String heldItemId();

    /** How tall the entity's eyes sit above its feet. */
    double eyeHeight();

    /** Half the entity's box width (the box spans twice this). */
    double boxWidth();

    /** The distance from this entity's feet to the point. */
    double distanceTo(double x, double y, double z);

    /** The distance between this entity's feet and the other's. */
    double distanceTo(EntityView other);
}
