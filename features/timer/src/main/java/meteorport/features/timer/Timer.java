package meteorport.features.timer;

import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Timer: changes the speed of everything in your game.
 *
 * <p>Meteor holds the game's tick timer: a mixin on the client clock multiplies each tick's
 * delta by the multiplier, so the whole client runs faster or slower while the server keeps
 * its own pace. The port has no tick-rate hook yet, so the module ships the multiplier and
 * reports the current value for the other modules that coordinate with Timer, and applies
 * nothing until the hook lands.
 *
 * <p>What needs the hook (docs/meteor/PATCHES.md, P-13; Meteor's {@code MinecraftClientMixin}
 * writing the client's timer field, today's TickRateManager): the multiplier itself. The
 * module's javadoc documents the exact place the adapter plugs it in.
 */
public final class Timer extends MeteorModule {

    private final FloatSetting multiplier = settings()
            .decimal("multiplier", "Multiplier", 0.1f, 20, 0.1f, 1.0f)
            .describedAs("How much faster (or slower) the client runs.");

    private double override = 1;

    public Timer() {
        super("timer", "Timer", "Changes the speed of everything in your game.", MeteorCategory.WORLD);
        // No tick listener: with the hook missing there is nothing per-tick to do, and an idle
        // module costs nothing. When P-13 lands, the adapter reads currentMultiplier() here.
    }

    /**
     * The multiplier in effect right now: an override (another module coordinating, Swarm's
     * pace) wins, else the setting while enabled, else 1. Meteor's {@code getMultiplier}.
     */
    public double currentMultiplier() {
        if (override != 1) {
            return override;
        }
        return isEnabled() ? multiplier.get() : 1;
    }

    /** Sets a temporary multiplier another module drives (1 puts the setting back in charge). */
    public void setOverride(double value) {
        override = value;
    }
}
