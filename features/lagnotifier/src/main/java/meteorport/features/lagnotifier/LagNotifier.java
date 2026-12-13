package meteorport.features.lagnotifier;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.TextElement;
import incari.framework.hud.Tone;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import org.jspecify.annotations.Nullable;

/**
 * Lag Notifier: tells you when the server has gone quiet.
 *
 * <p>Meteor watches the tick-rate counter from the server's keep-alives; the port's simplest
 * honest equivalent watches the packet stream: while you're in a world, any stretch without a
 * received packet past the threshold means the connection is starving, and the element shows
 * how long it has been quiet. The first packet back resets it, and joining a world resets the
 * clock.
 */
public final class LagNotifier extends MeteorModule {

    private final IntSetting threshold = settings()
            .integer("threshold", "Threshold (ms)", 250, 10000, 1000)
            .describedAs("How long without a received packet counts as lagging.");

    private long lastPacketMs;
    private long quietSinceMs = -1;
    private int lastShownSeconds = -1;
    private String cachedText = "";

    public LagNotifier() {
        super("lagnotifier", "Lag Notifier", "Shows when the server is lagging.", MeteorCategory.HUD);
        on(Events.PACKET_RECEIVE, (PacketListener) this::onPacket);
        on(Events.JOIN, (JoinListener) server -> lastPacketMs = 0);
        tickEveryTick();
        hud(new LagLine());
    }

    private void onPacket(PacketEvent packet) {
        lastPacketMs = System.currentTimeMillis();
        quietSinceMs = -1;
        lastShownSeconds = -1;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            quietSinceMs = -1;
            return;
        }
        long now = System.currentTimeMillis();
        if (lastPacketMs == 0) {
            lastPacketMs = now;
            return;
        }
        if (now - lastPacketMs >= threshold.get() && quietSinceMs < 0) {
            quietSinceMs = lastPacketMs;
            lastShownSeconds = -1;
        }
    }

    private final class LagLine extends TextElement {

        private LagLine() {
            super("lag", "Lag notifier", Anchor.TOP, 0, 2);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            if (quietSinceMs < 0) {
                return null;
            }
            int seconds = (int) ((System.currentTimeMillis() - quietSinceMs) / 1000) + 1;
            if (seconds != lastShownSeconds) {
                lastShownSeconds = seconds;
                cachedText = "Lagging (" + seconds + "s)";
            }
            return cachedText;
        }

        @Override
        protected @Nullable String widest() {
            return "Lagging (000s)";
        }

        @Override
        protected Tone tone() {
            return Tone.WARNING;
        }
    }
}
