package meteorport.features.autorespawn;

import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * AutoRespawn: automatically respawns after death.
 *
 * <p>Once a tick, while the module is on, a dead player leaves the death screen after the delay:
 * the port counts the configured ticks and then calls the facade's respawn the way Meteor's
 * death-screen hook does, so the death screen never shows unless the module is off or the delay
 * is long enough to catch it.
 *
 * <p>Known gap against Meteor 1:1: Meteor also records a death waypoint at the spot; the port's
 * waypoint system isn't writable from modules yet, so only the respawn is done. Meteor respawns
 * on the death tick itself; the delay (0) reproduces that exactly.
 */
public final class AutoRespawn extends MeteorModule {

    private final IntSetting delay = settings()
            .integer("delay", "Delay (ticks)", 0, 100, 0)
            .describedAs("Ticks on the death screen before respawning; 0 is Meteor's instant respawn.");

    private int deadTicks;

    public AutoRespawn() {
        super("autorespawn", "Auto Respawn", "Automatically respawns after death.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        deadTicks = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || !self.dead()) {
            deadTicks = 0;
            return;
        }
        if (deadTicks++ >= delay.get()) {
            deadTicks = 0;
            self.respawn();
        }
    }
}
