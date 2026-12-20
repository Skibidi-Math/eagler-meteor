package meteorport.features.tridentboost;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * TridentBoost: boosts you when using riptide with a trident, Meteor's way.
 *
 * <p>In water, the module watches for the riptide launch - the step where your velocity suddenly
 * multiplies while a trident is in hand - and scales that velocity by the boost setting, so
 * riptide III throws you harder. With {@code out-of-water} on, right-clicking a trident in the
 * rain-dry air gives you the launch velocity anyway, straight along your look direction.
 *
 * <p>Known gaps against Meteor 1:1: Meteor multiplies the riptide at the engine's velocity event
 * with the real riptide flag; the port detects the launch by its velocity spike (PATCHES, P-17
 * for the flag), so an oddly strong knockback while holding a trident can read as a launch once
 * per cooldown window. The out-of-water launch is a velocity gift, since the vanilla riptide
 * refuses to fire dry - the client-side spin and sound aren't reproduced.
 */
public final class TridentBoost extends MeteorModule {

    private static final String TRIDENT = "minecraft:trident";
    /** The launch reads as a riptide when the speed jumps this much past the last step. */
    private static final double SPIKE_FACTOR = 1.8;

    private static final double SPIKE_MIN_SPEED = 1.0;
    /** The out-of-water launch velocity per tick of boost, roughly a riptide I. */
    private static final double DRY_LAUNCH_SPEED = 2.0;

    private final FloatSetting multiplier = settings()
            .decimal("boost", "Boost", 0.1f, 10, 0.1f, 2)
            .describedAs("How much your velocity is multiplied by when using riptide.");
    private final BooleanSetting allowOutOfWater = settings()
            .bool("out-of-water", "Out of water", true)
            .describedAs("Launches you on a right click with a trident even out of water.");

    private double lastSpeed;
    private int cooldown;

    public TridentBoost() {
        super(
                "trident-boost",
                "Trident Boost",
                "Boosts you when using riptide with a trident.",
                MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onEnable() {
        lastSpeed = 0;
        cooldown = 0;
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        double speed = Math.sqrt(move.x() * move.x() + move.y() * move.y() + move.z() * move.z());
        if (self == null || self.dead() || cooldown > 0) {
            lastSpeed = speed;
            cooldown--;
            return;
        }
        boolean launch = TRIDENT.equals(self.heldItemId())
                && (self.touchingWater() || allowOutOfWater.get())
                && lastSpeed > 0.01
                && speed > lastSpeed * SPIKE_FACTOR
                && speed > SPIKE_MIN_SPEED;
        lastSpeed = speed;
        if (!launch) {
            cooldown--;
            return;
        }
        move.set(move.x() * multiplier.get(), move.y() * multiplier.get(), move.z() * multiplier.get());
        cooldown = 20;
    }

    private void onClick(int button) {
        if (button != ClickListener.RIGHT || !allowOutOfWater.get()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || cooldown > 0 || self.touchingWater()) {
            return;
        }
        if (!TRIDENT.equals(self.heldItemId()) || !self.openScreen().isEmpty()) {
            return;
        }
        double yaw = Math.toRadians(self.yaw());
        double pitch = Math.toRadians(self.pitch());
        double dx = -Math.sin(yaw) * Math.cos(pitch);
        double dy = -Math.sin(pitch);
        double dz = Math.cos(yaw) * Math.cos(pitch);
        double speed = DRY_LAUNCH_SPEED * multiplier.get();
        self.addVel(dx * speed, dy * speed, dz * speed);
        cooldown = 20;
    }
}
