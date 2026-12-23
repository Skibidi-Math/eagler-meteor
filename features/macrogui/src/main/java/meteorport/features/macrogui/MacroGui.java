package meteorport.features.macrogui;

import incari.framework.event.ChatEvent;
import incari.framework.event.ChatListener;
import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.commands.Command;
import meteorport.commands.Commands;

/**
 * Macro GUI: records what you do inside a GUI and plays it back later, DupersUnited's MacroGUI.
 *
 * <p>The mod records a GUI's actions &mdash; slot clicks, button clicks, chat and commands, the
 * soft close &mdash; with the delays between them, saves them by name, and replays them on a
 * keybind or a command. The port records the actions the events carry: container clicks and
 * buttons on {@link Events#PACKET_SEND} (the packets carry what you did), and the chat lines
 * that reach {@link Events#CHAT_SEND}. The gate runs the {@code .} commands before its
 * listeners, so a recorded step is the container work and the chat; a {@code .wait}-paced
 * command chain queues with {@code .wait} itself. Playback walks the steps on the module's
 * tick, holding the recorded gaps &mdash; the mod's delays &mdash; and sends each through the
 * facade: packets via {@link MeteorGame#sendPacket}, chat via {@link MeteorGame#sendChat} (the
 * gated send, so a replayed line runs where it was typed).
 *
 * <p>Macros live in the session's memory, keyed by name; the mod saves them under
 * {@code DupersUnited/macros/}, which the browser's file system can't promise, so a macro lasts
 * as long as the session unless a profile keeps the names.
 */
public final class MacroGui extends MeteorModule {

    /** One recorded step: what happened, and how many ticks to wait before it. */
    abstract static class Step {
        final int delay;

        Step(int delay) {
            this.delay = delay;
        }
    }

    /** A container packet to send again. */
    static final class PacketStep extends Step {
        final String typeName;
        final Object raw;

        PacketStep(int delay, String typeName, Object raw) {
            super(delay);
            this.typeName = typeName;
            this.raw = raw;
        }
    }

    /** A chat line or a command to send again. */
    static final class ChatStep extends Step {
        final String message;

        ChatStep(int delay, String message) {
            super(delay);
            this.message = message;
        }
    }

    private final BooleanSetting alwaysShowHud = settings()
            .bool("always-show-hud", "Always Show HUD", false)
            .describedAs("Shows the macro line even with no macro running.");
    private final StringSetting runningName = settings()
            .add(new StringSetting("hud-name", "HUD name", ""))
            .describedAs("The macro name the HUD line shows; the last run's name when blank.");

    /** The recorded macros, by name, in the order they were made. */
    private final Map<String, List<Step>> macros = new LinkedHashMap<>();

    /** The recording in progress, or null. */
    private List<Step> recording;

    /** The recording's name, from the record command. */
    private String recordingName;

    /** The last action's tick, for the delays between steps. */
    private long lastActionTick;

    /** The playback in progress: its name, its steps, its cursor. */
    private String playingName;

    private List<Step> playing;
    private int playingAt;
    private int playingWait;

    /** The tick counter the delays measure against. */
    private long tick;

    public MacroGui() {
        super("macrogui", "Macro GUI", "Records what you do inside a GUI and plays it back.", MeteorCategory.PACKET);
        tickEveryTick();
        on(Events.PACKET_SEND, (PacketListener) this::onPacket);
        on(Events.CHAT_SEND, (ChatListener) this::onChat);
        Commands.register(new Command(
                "macrogui",
                "macrogui record <name> [title] | finish | run <name> | list | delete <name>",
                "Records and replays what you do inside a GUI, the mod's MacroGUI.",
                this::onCommand));
        hud(new Line());
    }

    @Override
    protected void onTick() {
        tick++;
        if (playing == null) {
            return;
        }
        if (++playingWait < playing.get(playingAt).delay) {
            return;
        }
        Step step = playing.get(playingAt);
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            stopPlaying();
            return;
        }
        if (step instanceof PacketStep packet) {
            incari.framework.event.PacketEvent event = new incari.framework.event.PacketEvent();
            event.reset(packet.typeName, packet.raw);
            game.sendPacket(event);
        } else if (step instanceof ChatStep chat) {
            // The gated send: a recorded command re-enters the dispatcher and runs; plain chat
            // goes out as chat. The silent send would bypass the gate and miss both.
            game.sendChat(chat.message);
        }
        playingWait = 0;
        playingAt++;
        if (playingAt >= playing.size()) {
            info("Macro " + playingName + " finished.");
            stopPlaying();
        }
    }

    private void onPacket(PacketEvent packet) {
        if (recording == null) {
            return;
        }
        if (!packet.typeName().startsWith("ServerboundContainerClick")
                && !packet.typeName().startsWith("ServerboundContainerButtonClick")) {
            return;
        }
        Object raw = packet.raw();
        if (raw == null) {
            return;
        }
        record(new PacketStep(delaySinceLast(), packet.typeName(), raw));
        packet.cancel();
    }

    private void onChat(ChatEvent chat) {
        if (recording == null) {
            return;
        }
        String message = chat.message();
        if (message == null || message.isBlank()) {
            return;
        }
        // The recording's own commands don't record themselves.
        if (isOwnCommand(message)) {
            return;
        }
        // A recorded command keeps its prefix and re-enters the gate on replay (a recorded .wait
        // or .click runs as itself); plain chat goes out as chat.
        record(new ChatStep(delaySinceLast(), message));
    }

    private int delaySinceLast() {
        int gap = (int) Math.min(Integer.MAX_VALUE, tick - lastActionTick);
        lastActionTick = tick;
        return gap;
    }

    private void record(Step step) {
        recording.add(step);
    }

    private void stopPlaying() {
        playing = null;
        playingName = null;
        playingAt = 0;
        playingWait = 0;
    }

    private void onCommand(Command.Context context) {
        if (context.args().isEmpty()) {
            context.error("Usage: .macrogui record <name> [title] | finish | run <name> | list | delete <name>");
            return;
        }
        String action = context.args().get(0).toLowerCase(Locale.ROOT);
        switch (action) {
            case "record" -> {
                if (context.args().size() < 2) {
                    context.error("Usage: .macrogui record <name> [title]");
                    return;
                }
                String name = context.args().get(1);
                if (macros.containsKey(name) || recording != null) {
                    context.error("A macro named " + name + " already exists, or a recording is running.");
                    return;
                }
                recording = new ArrayList<>();
                recordingName = name;
                lastActionTick = tick;
                context.info("Recording macro " + name + ". Finish with .macrogui finish.");
            }
            case "finish", "end" -> {
                if (recording == null) {
                    context.error("No recording is running.");
                    return;
                }
                List<Step> steps = recording;
                String name = recordingName == null ? "macro-1" : recordingName;
                recording = null;
                recordingName = null;
                if (steps.isEmpty()) {
                    context.error("The recording had nothing in it; nothing saved.");
                    return;
                }
                macros.put(name, steps);
                context.info(
                        "Saved " + steps.size() + " step(s) as " + name + ". Run it with .macrogui run " + name + ".");
            }
            case "run" -> {
                if (context.args().size() < 2) {
                    context.error("Usage: .macrogui run <name>");
                    return;
                }
                String name = context.args().get(1);
                List<Step> steps = macros.get(name);
                if (steps == null) {
                    context.error("No macro named " + name + ". (.macrogui list shows what's saved.)");
                    return;
                }
                if (playing != null) {
                    context.error("A macro is already running.");
                    return;
                }
                if (meteor() == null || meteor().self() == null) {
                    context.error("No world joined.");
                    return;
                }
                playing = steps;
                playingName = name;
                playingAt = 0;
                playingWait = 0;
                runningName.set(name);
                context.info("Running macro " + name + " (" + steps.size() + " step(s)).");
            }
            case "list" -> {
                if (macros.isEmpty()) {
                    context.info("No macros saved this session. Record one with .macrogui record <name>.");
                } else {
                    context.info("Macros (" + macros.size() + "): " + String.join(", ", macros.keySet()));
                }
            }
            case "delete", "remove" -> {
                if (context.args().size() < 2) {
                    context.error("Usage: .macrogui delete <name>");
                    return;
                }
                String name = context.args().get(1);
                if (macros.remove(name) == null) {
                    context.error("No macro named " + name + ".");
                } else {
                    context.info("Deleted " + name + ".");
                }
            }
            default ->
                context.error("Usage: .macrogui record <name> [title] | finish | run <name> | list | delete <name>");
        }
    }

    /** Whether a recording or a playback is running (the HUD line). */
    public boolean busy() {
        return recording != null || playing != null;
    }

    /** The name the HUD line shows: the running macro's, or the last one run. */
    String hudName() {
        if (playing != null) {
            return playingName;
        }
        return runningName.get();
    }

    private final class Line extends HudElement {

        private Line() {
            super("macrogui", "Macro GUI", Anchor.TOP_LEFT, 2, 40);
        }

        @Override
        public int width(HudCanvas canvas) {
            return Math.max(canvas.textWidth("Active GUI Macro"), canvas.textWidth("> " + hudName()));
        }

        @Override
        public int height(HudCanvas canvas) {
            return (alwaysShowHud.get() || busy()) ? canvas.lineHeight() * 2 : 0;
        }

        @Override
        public void draw(HudCanvas canvas) {
            if (!alwaysShowHud.get() && !busy()) {
                return;
            }
            canvas.text("Active GUI Macro", 0, 0, 0xFFFFC0E0);
            canvas.text("> " + (busy() ? hudName() : "None"), 0, canvas.lineHeight(), 0xFFB080C0);
        }
    }

    /** Whether the message is the macro command itself: it never records. */
    static boolean isOwnCommand(String message) {
        return message != null && message.toLowerCase(Locale.ROOT).startsWith(".macrogui");
    }

    /** How many macros the session holds (the test's window). */
    int count() {
        return macros.size();
    }
}
