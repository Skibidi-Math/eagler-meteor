package meteorport.features.rotation;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.util.Rotations;

/**
 * Rotation: changes and locks your yaw and pitch.
 *
 * <p>Simple mode holds the set angle every tick, both axes independently; Smart mode snaps to the
 * compass points and the pitch steps (45 degrees around, 30 up and down) while leaving small
 * movements alone, exactly Meteor's rounding; None on an axis leaves it alone.
 *
 * <p>Two ways to apply the lock: with hold off the player's own view is set (Meteor's client-side
 * lock, what you see and what the packets carry agree); with hold on the angle goes through the
 * port's server-side rotation queue every tick instead, at the priority you pick, so other
 * modules' rotations win or lose by that priority and your view stays free.
 */
public final class Rotation extends MeteorModule {

    private enum LockMode {
        None,
        Smart,
        Simple
    }

    private final ChoiceSetting<LockMode> yawLockMode = settings()
            .choice("yaw-lock-mode", "Yaw lock mode", LockMode.values(), LockMode.Simple, mode -> switch (mode) {
                case None -> "None";
                case Smart -> "Smart";
                case Simple -> "Simple";
            });
    private final FloatSetting yawAngle = settings().decimal("yaw-angle", "Yaw angle", 0, 360, 1, 0);
    private final ChoiceSetting<LockMode> pitchLockMode = settings()
            .choice("pitch-lock-mode", "Pitch lock mode", LockMode.values(), LockMode.Simple, mode -> switch (mode) {
                case None -> "None";
                case Smart -> "Smart";
                case Simple -> "Simple";
            });
    private final FloatSetting pitchAngle = settings().decimal("pitch-angle", "Pitch angle", -90, 90, 1, 0);
    private final BooleanSetting hold = settings()
            .bool("hold", "Hold", false)
            .describedAs("Locks through the server-side rotation queue instead of your view.");
    private final IntSetting priority = settings()
            .integer("priority", "Priority", 1, 3, 2)
            .describedAs("The queue priority while holding; 3 beats every other module.");

    public Rotation() {
        super("rotation", "Rotation", "Changes and locks your yaw and pitch.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        Rotations.clear();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        float yaw =
                switch (yawLockMode.get()) {
                    case None -> self.yaw();
                    case Simple -> yawAngle.get() % 360.0f;
                    case Smart -> Math.round((self.yaw() + 1.0f) / 45.0f) * 45.0f;
                };
        float pitch =
                switch (pitchLockMode.get()) {
                    case None -> self.pitch();
                    case Simple -> pitchAngle.get();
                    case Smart -> Math.round((self.pitch() + 1.0f) / 30.0f) * 30.0f;
                };
        if (yaw == self.yaw() && pitch == self.pitch()) {
            return;
        }
        if (hold.get()) {
            Rotations.queue(Rotations.wrapDegrees(yaw), pitch, priority.get(), 1, false);
        } else {
            self.setRotation(yaw, pitch);
        }
    }
}
