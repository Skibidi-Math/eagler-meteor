package meteorport.features.cameratweaks;

import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Camera Tweaks: the third-person camera your way, Meteor's CameraTweaks.
 *
 * <p>The port takes the one tweak the facade serves: with smooth camera on, the view glides
 * instead of snapping, which pairs with the zoom the framework offers. The settings keep
 * Meteor's shape — the clip through walls, the camera distance, the scroll wheel and its
 * sensitivity — so profiles stay close to Meteor's.
 *
 * <p>Known gaps against Meteor 1:1: the module's substance. Meteor moves the third-person camera
 * farther out than the game allows, lets it clip through blocks instead of pulling in, and
 * scrolls the distance with the mouse. The facade places the camera itself and exposes no
 * distance, no clip flag and no scroll event, so none of those three can be honored. Hooks: the
 * camera's position and clip on the camera event, and a scroll event (see the README).
 */
public final class CameraTweaks extends MeteorModule {

    private final BooleanSetting clip = settings().bool("clip", "Clip through blocks", true);
    private final FloatSetting cameraDistance = settings()
            .decimal("camera-distance", "Camera distance", 0, 64, 0.5f, 4)
            .describedAs("How far the third-person camera sits from the player.");
    private final BooleanSetting smooth = settings()
            .bool("smooth-camera", "Smooth camera", false)
            .describedAs("Glides the view like the game's cinematic camera while the module is on.");

    public CameraTweaks() {
        super("camera-tweaks", "Camera Tweaks", "Controls your third-person camera.", MeteorCategory.RENDER);
        on(Events.TICK, this::tick);
    }

    private void tick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        game.overrideSmoothCamera(smooth.get());
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game != null) {
            game.overrideSmoothCamera(false);
        }
    }

    /** The distance the camera would sit at, kept for the hook to take. */
    public float distance() {
        return cameraDistance.get();
    }

    /** Whether the camera would clip through blocks, kept for the hook to take. */
    public boolean clips() {
        return isEnabled() && clip.get();
    }
}
