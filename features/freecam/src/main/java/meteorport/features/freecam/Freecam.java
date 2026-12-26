package meteorport.features.freecam;

import incari.framework.event.CameraAngles;
import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.LeaveListener;
import incari.framework.event.PlayerMove;
import incari.framework.event.Turn;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Freecam: your camera leaves your body, Meteor's Freecam.
 *
 * <p>While on, the port takes the mouse's turns away from the player and keeps them for the
 * camera: the camera looks where you steer while your body stays facing where it was, and the
 * player stands still — Meteor freezes the player the same way. Looking about from a still body
 * is the honest slice of freecam the facade serves.
 *
 * <p>Known gaps against Meteor 1:1: the camera never leaves the player's eyes. Meteor moves the
 * camera through the world on its own position, flying with the keys, through walls, and swaps
 * the player out for a fake copy so others see it stand still; the facade's camera event carries
 * only the angles, no position to move, and there is no scroll or key event to fly by. The
 * speed setting is kept for the hook. Interactions are not blocked either: clicking still acts
 * from the player. Hooks: a camera position override, movement input while detached, and the
 * fake-player swap (see the README).
 */
public final class Freecam extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting speed = settings()
            .decimal("speed", "Speed", 0, 20, 0.1f, 1)
            .describedAs("How fast the camera would fly, once the position hook lands.");

    private final BooleanSetting freeze = settings()
            .bool("freeze-player", "Freeze the player", true)
            .describedAs("Stands your player still while you look around.");

    /** The camera's own angles, taken from the mouse and handed to the camera each frame. */
    private float camYaw;

    private float camPitch;

    public Freecam() {
        super(
                "freecam",
                "Freecam",
                "Detaches your view from your body so you can look about freely.",
                MeteorCategory.RENDER);
        on(Events.TURN, this::onTurn);
        on(Events.CAMERA, this::onCamera);
        on(Events.MOVE, this::onMove);
        on(Events.JOIN, (JoinListener) server -> turnOff());
        on(Events.LEAVE, (LeaveListener) this::turnOff);
    }

    /** Freecam doesn't carry across worlds, as in the mod. */
    private void turnOff() {
        if (isEnabled()) {
            toggle();
        }
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null) {
            camYaw = game.self().yaw();
            camPitch = game.self().pitch();
        } else {
            camYaw = 0;
            camPitch = 0;
        }
    }

    private void onTurn(Turn turn) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        // The mouse steers the camera, not the player.
        camYaw += turn.yaw();
        camPitch = Math.max(-90, Math.min(90, camPitch + turn.pitch()));
        turn.consume();
    }

    private void onCamera(CameraAngles camera) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        camera.set(camYaw, camPitch);
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || !freeze.get()) {
            return;
        }
        move.cancel();
    }
}
