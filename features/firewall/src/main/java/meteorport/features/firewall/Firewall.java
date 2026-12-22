package meteorport.features.firewall;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.PacketListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import org.jspecify.annotations.Nullable;

/**
 * Firewall: the packets you send under rules, UI Utils' MCFW.
 *
 * <p>Rules name packets by MCFW's own key - the simple name without its {@code
 * Serverbound}/{@code Clientbound} lead and {@code Packet} tail, nested kinds after a dot,
 * lowercased: {@code chat}, {@code moveplayer.pos}, {@code containerclick} - and give them one
 * of four actions: {@code allow} passes it even against an {@code all} rule, {@code drop}
 * cancels it, {@code delay} cancels it into a queue a release sends again in order, and {@code
 * log} prints the chat line UI Utils prints. A packet's own rule beats the {@code all}
 * wildcard; what no rule names passes.
 *
 * <p>UI Utils keeps its rules in a command-driven map; the port keeps them in a setting (the
 * profile config) and the {@code .firewall} command edits it: the same verbs, {@code add},
 * {@code remove}, {@code list}, {@code reset}, plus {@code release} and {@code clear} for the
 * delayed queue.
 */
public final class Firewall extends MeteorModule {

    /** What a rule does with a packet. */
    public enum Action {
        ALLOW,
        DROP,
        DELAY,
        LOG;

        /** The name a rule line carries, or null. */
        public static @Nullable Action of(String name) {
            return switch (name.toLowerCase(Locale.ROOT)) {
                case "allow" -> ALLOW;
                case "drop" -> DROP;
                case "delay" -> DELAY;
                case "log" -> LOG;
                default -> null;
            };
        }
    }

    /** One held packet: the type name and the raw packet, released in the order held. */
    public record Held(String typeName, @Nullable Object raw) {}

    private final StringSetting rules = settings()
            .add(new StringSetting("rules", "Rules", ""))
            .describedAs("Comma-separated packet=action rules, e.g. ServerboundChatPacket=log, all=drop.");
    private final BooleanSetting logToChat = settings()
            .add(new BooleanSetting("log-to-chat", "Log to chat", true))
            .describedAs("Whether LOG rules print their line in the chat HUD.");

    /** The rule table the setting parses into; rebuilt whenever the setting changes. */
    private final Map<String, Action> parsed = new LinkedHashMap<>();

    private String parsedFrom = null;

    /** The packets a DELAY rule held, in the order they were held. */
    private final List<Held> held = new ArrayList<>();

    public Firewall() {
        super("firewall", "Firewall", "Rules for the packets you send.", MeteorCategory.PACKET);
        on(Events.PACKET_SEND, (PacketListener) this::onSend);
        meteorport.commands.Commands.register(new meteorport.commands.Command(
                "firewall",
                "firewall [add|remove|list|reset|release|clear] ...",
                "Edits the packet firewall's rules and its held queue.",
                this::onCommand));
    }

    /** The .firewall command: the same verbs MCFW's command has. */
    private void onCommand(meteorport.commands.Command.Context context) {
        java.util.Map<String, Action> table = table();
        if (context.args().isEmpty()) {
            context.info("Firewall is " + (isEnabled() ? "on" : "off") + ". Rules: "
                    + (table.isEmpty() ? "none" : describe(table)));
            return;
        }
        String verb = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
        switch (verb) {
            case "on", "enable" -> {
                if (!isEnabled()) {
                    toggle();
                }
                context.info("MCFW enabled.");
            }
            case "off", "disable" -> {
                if (isEnabled()) {
                    toggle();
                }
                context.info("MCFW disabled.");
            }
            case "add" -> {
                if (context.args().size() < 3) {
                    context.error("Usage: .firewall add <packet|all> <allow|drop|delay|log>");
                    return;
                }
                Action action = Action.of(context.args().get(2));
                if (action == null) {
                    context.error("Invalid filter type. Use: allow, drop, delay, log.");
                    return;
                }
                String packet = context.args().get(1).toLowerCase(java.util.Locale.ROOT);
                table.put(packet, action);
                setRules(table);
                context.info("Rule added: " + packet + " -> " + action.name());
            }
            case "remove", "rm" -> {
                if (context.args().size() < 2) {
                    context.error("Usage: .firewall remove <packet|all>");
                    return;
                }
                String packet = context.args().get(1).toLowerCase(java.util.Locale.ROOT);
                if (table.remove(packet) == null) {
                    context.error("No rule found for: " + packet);
                    return;
                }
                setRules(table);
                context.info("Rule removed for: " + packet);
            }
            case "list", "ls" -> {
                if (table.isEmpty()) {
                    context.info("No active MCFW rules.");
                    return;
                }
                context.info("Active MCFW Rules:\n" + describe(table));
            }
            case "reset" -> {
                int count = table.size();
                setRules(new java.util.LinkedHashMap<>());
                context.info("All " + count + " MCFW rules have been cleared.");
            }
            case "release" -> {
                int released = releaseAll();
                context.info("Released " + released + " delayed packets.");
            }
            case "clear", "flush" -> {
                int dropped = clear();
                context.info("Cleared " + dropped + " delayed packets from the queue.");
            }
            default ->
                context.error("Unknown verb '" + verb + "'. Use on, off, add, remove, list, reset, release or clear.");
        }
    }

    /** The rules as one listing, one {@code name -> action} pair a line. */
    private static String describe(java.util.Map<String, Action> table) {
        StringBuilder text = new StringBuilder();
        for (java.util.Map.Entry<String, Action> rule : table.entrySet()) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append(rule.getKey())
                    .append(" -> ")
                    .append(rule.getValue().name().toLowerCase(java.util.Locale.ROOT));
        }
        return text.toString();
    }

    private void onSend(PacketEvent packet) {
        Map<String, Action> table = table();
        Action action = resolve(table, packet.typeName());
        if (action == null || action == Action.ALLOW) {
            return;
        }
        switch (action) {
            case DROP -> packet.cancel();
            case DELAY -> {
                packet.cancel();
                held.add(new Held(packet.typeName(), packet.raw()));
            }
            case LOG -> {
                if (logToChat.get()) {
                    info("[MCFW] Logged: " + shortName(packet.typeName()));
                }
            }
            default -> {}
        }
    }

    /** The parsed rule table, rebuilt when the setting's text changed. */
    public synchronized Map<String, Action> table() {
        String text = rules.get();
        if (parsedFrom == null || !parsedFrom.equals(text)) {
            parsed.clear();
            parsed.putAll(parse(text));
            parsedFrom = text;
        }
        return parsed;
    }

    /** Replaces the rules with {@code lines} (the command writes back through the setting). */
    public synchronized void setRules(Map<String, Action> lines) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Action> rule : lines.entrySet()) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(rule.getKey()).append("=").append(rule.getValue().name().toLowerCase(Locale.ROOT));
        }
        rules.set(text.toString());
        parsed.clear();
        parsed.putAll(lines);
        parsedFrom = rules.get();
    }

    /** The packets the DELAY rules held, in order, then the empty queue. */
    public synchronized List<Held> drain() {
        List<Held> released = new ArrayList<>(held);
        held.clear();
        return released;
    }

    /** Drops the held queue without sending it; how many were dropped. */
    public synchronized int clear() {
        int size = held.size();
        held.clear();
        return size;
    }

    /** How many packets the DELAY rules are holding. */
    public synchronized int holding() {
        return held.size();
    }

    /** Sends a held packet again, silently: it was already heard once. */
    private void release(Held heldPacket) {
        meteorport.MeteorGame game = meteor();
        if (game != null) {
            game.sendPacketSilently(carried(heldPacket));
        }
    }

    /** A PacketEvent carrying a held packet, for the facade's silent send. */
    static incari.framework.event.PacketEvent carried(Held heldPacket) {
        incari.framework.event.PacketEvent event = new incari.framework.event.PacketEvent();
        event.reset(heldPacket.typeName(), heldPacket.raw());
        return event;
    }

    /**
     * Sends the whole held queue in order, the release the {@code .firewall release} command
     * runs: the packets go out silently and the queue empties. Returns how many went out.
     */
    public int releaseAll() {
        List<Held> released = drain();
        for (Held heldPacket : released) {
            release(heldPacket);
        }
        return released.size();
    }

    /**
     * The rule a packet type falls under, MCFW's model: the rule whose key is the packet's own
     * name (its simple name without the {@code Serverbound} lead and {@code Packet} tail, nested
     * kinds after a dot, lowercased - {@link #shortName}) wins over the {@code all} wildcard, and
     * {@code allow} is a match like any other.
     *
     * <p>The shipped mod carries one quirk, kept 1:1: a packet with no rule of its own is never
     * dropped by the {@code all} wildcard - MCFW's {@code handlePacket} nullifies a wildcard DROP
     * when the packet's own lookup reads ALLOW, so {@code all=drop} alone passes everything and
     * the wildcard drop only ever lands on kinds that have their own rule. The wildcard DELAY and
     * LOG work on unnamed packets as you'd expect.
     */
    public static @Nullable Action resolve(Map<String, Action> table, String typeName) {
        String key = shortName(typeName).toLowerCase(Locale.ROOT);
        Action specific = table.get(key);
        Action type = specific != null ? specific : table.get("all");
        // The shipped mod's guard: a packet without its own rule never falls to a wildcard DROP.
        if (specific == null && type == Action.DROP) {
            return null;
        }
        return type;
    }

    /**
     * Parses the rules text: comma-separated {@code fragment=action} pairs; a pair without an
     * {@code =} or with an unknown action is dropped. Later pairs win over earlier ones, so the
     * command's edits read back the way they were written.
     */
    @SuppressWarnings("StringSplitter")
    public static Map<String, Action> parse(String text) {
        Map<String, Action> table = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return table;
        }
        for (String pair : text.split(",")) {
            String line = pair.trim();
            int at = line.lastIndexOf('=');
            if (at <= 0) {
                continue;
            }
            String key = line.substring(0, at).trim().toLowerCase(Locale.ROOT);
            Action action = Action.of(line.substring(at + 1).trim());
            if (!key.isEmpty() && action != null) {
                table.put(key, action);
            }
        }
        return table;
    }

    /**
     * The name MCFW shows and keys rules by: the packet's simple name without its {@code
     * Serverbound}/{@code Clientbound} lead and {@code Packet} tail, nested kinds after a dot -
     * the yarn name minus {@code C2SPacket}, which is the same words in Mojang's names. The
     * outer class is stripped first, so {@code ServerboundMovePlayerPacket$Pos} reads {@code
     * MovePlayer.Pos}.
     */
    public static String shortName(String typeName) {
        String outer = typeName;
        String nested = null;
        int dollar = outer.lastIndexOf('$');
        if (dollar >= 0) {
            nested = outer.substring(dollar + 1);
            outer = outer.substring(0, dollar);
        }
        int dot = outer.lastIndexOf('.');
        if (dot >= 0) {
            outer = outer.substring(dot + 1);
        }
        for (String tail : new String[] {"Packet"}) {
            if (outer.endsWith(tail) && outer.length() > tail.length()) {
                outer = outer.substring(0, outer.length() - tail.length());
            }
        }
        if (outer.startsWith("Serverbound") && outer.length() > "Serverbound".length()) {
            outer = outer.substring("Serverbound".length());
        } else if (outer.startsWith("Clientbound") && outer.length() > "Clientbound".length()) {
            outer = outer.substring("Clientbound".length());
        }
        return nested == null ? outer : outer + "." + nested;
    }
}
