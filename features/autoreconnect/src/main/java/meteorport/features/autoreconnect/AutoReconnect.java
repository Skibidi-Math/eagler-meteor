package meteorport.features.autoreconnect;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.LeaveListener;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Auto Reconnect: reconnects when you're disconnected from a server.
 *
 * <p>Meteor remembers the last server address on connect, injects a countdown and a reconnect
 * button into the disconnect screen, and rejoins after the delay. The port can detect leaving a
 * world ({@code Events.LEAVE}) and arriving ({@code Events.JOIN}), but joining a server is the
 * game's own flow: there's no reconnect screen hook yet.
 *
 * <p>What needs the hook (docs/meteor/PATCHES.md, P-22; Meteor's
 * {@code DisconnectedScreenMixin} plus its {@code ServerConnectBeginEvent} capture): the
 * countdown, the automatic rejoin, and the disconnect-screen button hiding. Until then the
 * module reports the disconnect and what it would have done, and remembers the last server
 * for the hook.
 */
public final class AutoReconnect extends MeteorModule {

    private final IntSetting delay = settings()
            .integer("delay", "Delay (seconds)", 0, 60, 4)
            .describedAs("Seconds to wait before reconnecting; the hook honours it once it lands.");

    private String lastServer = "";
    private boolean leftWorld;

    public AutoReconnect() {
        super("autoreconnect", "Auto Reconnect", "Automatically reconnects when disconnected.", MeteorCategory.MISC);
        on(Events.JOIN, (JoinListener) server -> lastServer = server);
        on(Events.LEAVE, (LeaveListener) () -> leftWorld = true);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        leftWorld = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        if (!leftWorld) {
            return;
        }
        leftWorld = false;
        if (lastServer.isEmpty()) {
            return;
        }
        info("Disconnected from " + lastServer + "; reconnect in " + delay.get()
                + " s needs the reconnect-screen hook (docs/meteor/PATCHES.md, P-22).");
    }

    /** The last server address seen, for the reconnect flow once P-22 lands. */
    public String lastServer() {
        return lastServer;
    }
}
