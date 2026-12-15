package incari.framework.event;

/** Receives {@link Events#MOVE}. */
@FunctionalInterface
public interface MoveListener {

    /** One physics step of the player's movement, before it applies. */
    void onMove(PlayerMove move);
}
