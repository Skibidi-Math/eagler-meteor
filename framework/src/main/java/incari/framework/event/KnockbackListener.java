package incari.framework.event;

/** Receives {@link Events#KNOCKBACK}. */
@FunctionalInterface
public interface KnockbackListener {

    /** A push the server gave the player's motion. */
    void onKnockback(Knockback knockback);
}
