package meteorport.features.tpscounter;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.TextElement;
import incari.framework.hud.Tone;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import org.jspecify.annotations.Nullable;

/**
 * TPSCounter: estimates the server's TPS on your HUD, DupersUnited's TPSCounter.
 *
 * <p>The server sends a time-update packet every twenty ticks it runs; how far apart two of
 * them arrive says how long those ticks took. Each arrival moves the estimate a fifth of the
 * way toward what that gap implies, clamped at the game's twenty - DupersUnited's smoothing -
 * and past ten quiet seconds the element says the server is frozen, with the quiet stretch in
 * seconds.
 */
public final class TPSCounter extends MeteorModule {

    /** The TPS a healthy server runs at: the game's tick rate. */
    static final double FULL_TPS = 20.0;
    /** A gap this long without any time packet reads as frozen (the mod's ten seconds). */
    static final long FROZEN_AFTER_MS = 10_000;
    /** How much of the estimate one arrival moves (the mod's 0.8 keep, 0.2 sample). */
    static final double SAMPLE_WEIGHT = 0.2;

    private double tps = FULL_TPS;
    private long lastArrivalMs;
    private boolean hadArrival;
    private String cachedText = "";
    private double cachedTps = -1;
    private int cachedFrozenSeconds = -1;

    public TPSCounter() {
        super("tpscounter", "TPS Counter", "Estimates the server's TPS on your HUD.", MeteorCategory.HUD);
        on(Events.PACKET_RECEIVE, (PacketListener) this::onPacket);
        on(Events.JOIN, (JoinListener) server -> reset());
        hud(new TpsLine());
    }

    private void onPacket(PacketEvent packet) {
        // The name fragment covers every shape the type carries; only time updates arrive here.
        if (!packet.typeName().contains("ClientboundSetTimePacket")) {
            return;
        }
        long now = System.currentTimeMillis();
        if (hadArrival) {
            long gap = Math.max(1, now - lastArrivalMs);
            // The mod's formula: a time packet covers twenty ticks, so a gap of gap ms says the
            // server ran those twenty ticks in gap ms - instant TPS = 20000 / gap, clamped at 20.
            double instant = 20_000.0 / gap;
            double sample = Math.min(FULL_TPS, instant);
            tps = Math.max(0.0, Math.min(FULL_TPS, tps * (1 - SAMPLE_WEIGHT) + sample * SAMPLE_WEIGHT));
        }
        lastArrivalMs = now;
        hadArrival = true;
    }

    private void reset() {
        tps = FULL_TPS;
        hadArrival = false;
        cachedTps = -1;
        cachedFrozenSeconds = -1;
    }

    /** The estimate now, or a frozen read when the time packets went quiet. */
    @Nullable
    String reading(long now) {
        if (!hadArrival) {
            return null;
        }
        if (now - lastArrivalMs > FROZEN_AFTER_MS) {
            int seconds = (int) ((now - lastArrivalMs) / 1000);
            if (seconds != cachedFrozenSeconds) {
                cachedFrozenSeconds = seconds;
                cachedText = "Server TPS: FROZEN (" + String.format("%.1f", (double) seconds) + "s)";
            }
            return cachedText;
        }
        cachedFrozenSeconds = -1;
        if (tps != cachedTps) {
            cachedTps = tps;
            cachedText = "Server TPS: " + String.format("%.1f", tps);
        }
        return cachedText;
    }

    /** The line's tone: red under 12, yellow under 17, green at 17 up - the mod's thresholds. */
    static Tone toneFor(double tps) {
        if (tps < 12.0) {
            return Tone.NEGATIVE;
        }
        if (tps < 17.0) {
            return Tone.WARNING;
        }
        return Tone.POSITIVE;
    }

    private final class TpsLine extends TextElement {

        private TpsLine() {
            super("tps", "Server TPS", Anchor.TOP, 0, 4);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            return reading(System.currentTimeMillis());
        }

        @Override
        protected @Nullable String widest() {
            return "Server TPS: 00.0";
        }

        @Override
        protected Tone tone() {
            return cachedFrozenSeconds >= 0 ? Tone.NEGATIVE : toneFor(tps);
        }
    }
}
