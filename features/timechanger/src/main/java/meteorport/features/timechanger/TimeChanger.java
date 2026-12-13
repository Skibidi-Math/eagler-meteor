package meteorport.features.timechanger;

import incari.framework.event.Events;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Time Changer: holds the time of day you see, Meteor's TimeChanger.
 *
 * <p>Every tick, while on, the port pins the sky's clock to the chosen hour on your screen only;
 * when the module is off, the world's time comes back. Meteor's version cancels the server's
 * time packet and rewrites the level's clock; the facade offers the same visible result through
 * its sky override, which the game restores on its own when the module lets go.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's rewrite also stops every client-side system that
 * reads the time (spawn checks, sky color transitions, the debug readout). The port's override
 * covers what the player sees — the sky, its light and the celestial bodies — and leaves the
 * world's clock, the debug readout and the server untouched. Weather stays the world's own; the
 * Weather Changer module pairs with this one for that.
 */
public final class TimeChanger extends MeteorModule {

    private final IntSetting hour =
            settings().integer("hour", "Time", 0, 23, 12).describedAs("The hour the sky shows, 0 midnight to 12 noon.");

    public TimeChanger() {
        super(
                "time-changer",
                "Time Changer",
                "Pins the time of day you see, on your screen only.",
                MeteorCategory.RENDER);
        on(Events.TICK, this::tick);
    }

    private void tick() {
        MeteorGame game = meteor();
        if (game == null || game.worldView() == null) {
            return;
        }
        game.overrideSky(null, ticks(hour.get()));
    }

    @Override
    protected void onEnable() {
        tick();
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game != null) {
            game.overrideSky(null, -1);
        }
    }

    /** The game's ticks for {@code hour} o'clock: its day starts at 6:00. */
    private static int ticks(int hour) {
        return Math.floorMod(hour - 6, 24) * 1000;
    }
}
