package meteorport.features.payall;

import incari.framework.event.Events;
import incari.framework.event.LeaveListener;
import incari.framework.event.SuggestionsEvent;
import incari.framework.event.SuggestionsListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import org.jspecify.annotations.Nullable;

/**
 * PayAll: scans the online players and pays each of them - aurickk's Pay Everyone with
 * DupersUnited's pay-all queue.
 *
 * <p>The scan is the TabScan: the client asks the server for command completions on {@code
 * pay <prefix>} for every one-character prefix (blank, a-z, 0-9, {@code _}, {@code _}), and the
 * names that come back are the players online. A reply of exactly {@link #SUGGESTION_CAP}
 * names is a truncated page: the prefix is split, one letter deeper, up to {@link
 * #MAX_SUBDIVISION_DEPTH} deep. The pay queue is what the scan found (or the plain tab list
 * through the same prefix scan when the server's pay command answers it), minus yourself,
 * shuffled; every {@code delay} milliseconds one {@code pay <name> <amount>} goes out, with
 * {@code auto divide} splitting the amount by the queue's size and {@code double send} paying
 * the same player twice, one delay apart.
 *
 * <p>Everything runs on the client tick - no threads, the browser client has none to spare.
 */
public final class PayAll extends MeteorModule {

    /** A suggestion page this big is a truncated one: the prefix subdivides. */
    public static final int SUGGESTION_CAP = 1000;
    /** How deep a prefix may split before the scan gives up on it. */
    public static final int MAX_SUBDIVISION_DEPTH = 3;
    /** Requests left hanging this long are dropped so the scan can finish even when an answer never comes. */
    static final long REQUEST_TIMEOUT_MS = 5_000;
    /** The command-probe id, out of the scan's range: UI Utils' and Pay Everyone's own. */
    public static final int PLUGIN_PROBE_ID = 99998;
    /** Where the scan's request ids start, above the game's own tab-complete ids. */
    public static final int SCAN_ID_BASE = 10_000;

    /** Names no server would let you pay: selector stars, the @ selectors, the everyone words. */
    private static final Set<String> NOT_PLAYERS = Set.of("*", "**", "***", "all", "everyone", "@a", "@p", "@r", "@s");

    /** The mod's command template (its "/pay <p> <a>"): {@code <p>} the player, {@code <a>} the amount. */
    private final StringSetting payCommand = settings()
            .add(new StringSetting("command", "Command", "/pay <p> <a>"))
            .describedAs("The command a payment runs, with <p> for the player and <a> for the"
                    + " amount; a leading slash is optional.");

    private final StringSetting amount = settings()
            .add(new StringSetting("amount", "Amount", ""))
            .describedAs("What each player gets: a number, 5k, 2.5m, or a 100-500 range.");
    private final BooleanSetting autoDivide = settings()
            .add(new BooleanSetting("auto-divide", "Auto divide", true))
            .describedAs("Split the amount by the queue's size before paying (the mod ships it on).");
    private final BooleanSetting doubleSend = settings()
            .add(new BooleanSetting("double-send", "Double send", false))
            .describedAs("Pay each player twice, one delay apart.");
    private final IntSetting delay = settings()
            .integer("delay", "Delay (ms)", 0, 60_000, 1_000)
            .describedAs("The pause between two players' payments.");
    private final IntSetting scanInterval = settings()
            .integer("scan-interval", "Scan interval (ms)", 1, 10_000, 50)
            .describedAs("The pause between two scan requests.");
    private final BooleanSetting tabScan = settings()
            .add(new BooleanSetting("tab-scan", "Enable TabScan", true))
            .describedAs("Scan before paying, when no scan has run yet.");

    /** What the module is doing. */
    public enum Phase {
        IDLE,
        SCANNING,
        PAYING
    }

    /** One scan request: the prefix it probes and how deep it already is. */
    private record Prefix(String text, int depth) {}

    private Phase phase = Phase.IDLE;
    private final ArrayDeque<Prefix> scanQueue = new ArrayDeque<>();
    private final Map<Integer, Prefix> outstanding = new HashMap<>();
    private final Map<Integer, Long> requestedAt = new HashMap<>();
    private int nextRequestId = SCAN_ID_BASE;
    /** The names the scan found, in the case the server sent them. */
    private final Set<String> found = new LinkedHashSet<>();
    /** The same names lowercased, the scan's dedupe. */
    private final Set<String> seen = new HashSet<>();
    /** The plugin probe's answers, the .plugins command's list. */
    private final List<String> pluginResults = new ArrayList<>();

    private int capHits;
    private int subdivisions;

    private final List<String> payQueue = new ArrayList<>();
    private int payIndex;
    private long nextPayAtMs;
    private long amountMin;
    private long amountMax;
    private final Random random = new Random();

    /** Set by the .plugins command: runs when the scan finishes instead of the pay queue. */
    public @Nullable Runnable scanListener;

    public PayAll() {
        super("payall", "Pay All", "Scans the online players and pays each of them.", MeteorCategory.PACKET);
        on(Events.SUGGESTIONS, (SuggestionsListener) this::onSuggestions);
        tickEveryTick();
        meteorport.commands.Commands.register(new meteorport.commands.Command(
                "payall",
                "payall <amount|start> | payall stop",
                "Pays the scanned players (Pay Everyone, DupersUnited's pay-all).",
                this::onPayAllCommand));
        meteorport.commands.Commands.register(new meteorport.commands.Command(
                "scan",
                "scan [stop]",
                "Scans the online players through the pay command's completions.",
                this::onScanCommand));
        meteorport.commands.Commands.register(new meteorport.commands.Command(
                "plugins",
                "plugins",
                "Probes the server's version command for the plugins it names.",
                this::onPluginsCommand));
        on(Events.LEAVE, (LeaveListener) this::forceReset);
    }

    /** The .payall command: an amount starts (scanning first when needed), stop cancels. */
    private void onPayAllCommand(meteorport.commands.Command.Context context) {
        if (!isEnabled()) {
            // The engine runs on the module's tick: a command can't drive it from a module
            // that's off, so the command turns the module on first, ClickSlot's way.
            toggle();
        }
        if (context.args().isEmpty()) {
            context.error("Usage: .payall <amount|start> | .payall stop");
            return;
        }
        String verb = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
        if (verb.equals("stop")) {
            // The mod's stop, its two lines.
            if (!paying() && !scanning()) {
                context.info("Payall is not currently running.");
                return;
            }
            stopPaying();
            context.info("Stopped PayAll process.");
            return;
        }
        boolean start = verb.equals("start");
        if (paying()) {
            context.info("Payall is already running.");
            return;
        }
        // start pays with the Amount setting (the mod's /du pay-all start); anything else is the
        // amount itself.
        String amountText = start ? amount.get().trim() : joinRest(context.args());
        if (amountText.isBlank()) {
            context.error(
                    start
                            ? "No amount set. Set the Amount setting or use .payall <amount>."
                            : "Usage: .payall <amount|start> | .payall stop");
            return;
        }
        String error = pay(amountText);
        if (error != null) {
            context.error(error);
            return;
        }
        // The mod's start line; the queue line comes when the scan has the names.
        context.info("Starting PayAll process...");
        if (scanning()) {
            context.info("The scan runs first; the payment starts when it's done.");
        }
    }

    /** The .scan command: a lone scan, or stop to cancel one. */
    private void onScanCommand(meteorport.commands.Command.Context context) {
        if (!isEnabled()) {
            toggle();
        }
        if (!context.args().isEmpty() && context.args().get(0).equalsIgnoreCase("stop")) {
            stopScan();
            return;
        }
        if (startScan()) {
            context.info("Starting scan...");
        } else if (scanning()) {
            context.info("Already scanning.");
        } else {
            context.error("No world joined.");
        }
    }

    /** The .plugins command: the probe goes through the scan's request path. */
    private void onPluginsCommand(meteorport.commands.Command.Context context) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            context.error("Not in a world.");
            return;
        }
        if (paying()) {
            context.error("Payall is still running; stop it first.");
            return;
        }
        if (!isEnabled()) {
            toggle();
        }
        if (scanning()) {
            context.info("Already scanning.");
            return;
        }
        // The probe's answer reports through the scan listener: the found names, one line.
        pluginResults.clear();
        scanListener = () -> {
            if (pluginResults.isEmpty()) {
                game.chatLine("Plugins", "Could not find any plugins.");
            } else {
                game.chatLine(
                        "Plugins", "Found " + pluginResults.size() + " plugins: " + String.join(", ", pluginResults));
            }
        };
        outstanding.put(PLUGIN_PROBE_ID, new Prefix("plugin-probe", 0));
        requestedAt.put(PLUGIN_PROBE_ID, System.currentTimeMillis());
        capHits = 0;
        subdivisions = 0;
        phase = Phase.SCANNING;
        nextPayAtMs = System.currentTimeMillis();
        // One probe request, then finishScan fires the listener when its answer lands.
        game.sendCommandSuggestion(PLUGIN_PROBE_ID, "/ver ");
        context.info("Probing the server's plugins...");
    }

    /** The arguments joined with spaces. */
    private static String joinRest(java.util.List<String> args) {
        StringBuilder joined = new StringBuilder();
        for (String arg : args) {
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(arg);
        }
        return joined.toString();
    }

    // ---------------------------------------------------------------------------------------------
    // Scanning.
    // ---------------------------------------------------------------------------------------------

    /** Starts the TabScan: every one-character prefix goes into the queue. Returns whether it started. */
    public boolean startScan() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || phase == Phase.SCANNING) {
            return false;
        }
        scanQueue.clear();
        outstanding.clear();
        requestedAt.clear();
        found.clear();
        seen.clear();
        capHits = 0;
        subdivisions = 0;
        nextRequestId = SCAN_ID_BASE;
        for (String prefix : SCAN_PREFIXES) {
            scanQueue.add(new Prefix(prefix, 0));
        }
        info("Starting scan (" + SCAN_PREFIXES.length + " prefixes, " + scanInterval.get()
                + "ms interval, subdivision: enabled, max depth " + MAX_SUBDIVISION_DEPTH + ")");
        phase = Phase.SCANNING;
        nextPayAtMs = 0;
        return true;
    }

    /** Stops a scan, keeping what it found: the .scan command's cancel. */
    public void stopScan() {
        if (phase == Phase.SCANNING) {
            phase = Phase.IDLE;
            scanQueue.clear();
            outstanding.clear();
            requestedAt.clear();
            found.clear();
            seen.clear();
            info("Scan cancelled");
        }
    }

    /** The names the scan found so far, in the order they arrived. */
    public List<String> scanned() {
        return new ArrayList<>(found);
    }

    /** Whether a scan is running. */
    public boolean scanning() {
        return phase == Phase.SCANNING;
    }

    /** Whether payments are going out. */
    public boolean paying() {
        return phase == Phase.PAYING;
    }

    private void onSuggestions(SuggestionsEvent event) {
        int id = event.id();
        Prefix prefix = outstanding.remove(id);
        if (prefix == null) {
            return;
        }
        requestedAt.remove(id);
        List<String> names = event.names();
        if (names != null) {
            if (prefix.text().equals("plugin-probe")) {
                // The probe reports whatever the server offers, not only player-shaped names:
                // DupersUnited's scanner takes any suggestion but yours.
                String self = selfName();
                for (String raw : names) {
                    String name = cleanName(raw);
                    if (!name.isEmpty() && !name.equalsIgnoreCase(self) && !pluginResults.contains(name)) {
                        pluginResults.add(name);
                    }
                }
                return;
            }
            for (String raw : names) {
                String name = cleanName(raw);
                if (isValidPlayerName(name) && seen.add(name.toLowerCase(Locale.ROOT))) {
                    found.add(name);
                }
            }
        }
        // Pay Everyone's cap is exact: a full page of 1000 is a truncated one.
        if (names != null && names.size() == SUGGESTION_CAP) {
            capHits++;
            if (prefix.depth() < MAX_SUBDIVISION_DEPTH) {
                subdivisions++;
                for (String deeper : SCAN_PREFIXES) {
                    if (!deeper.isEmpty()) {
                        scanQueue.add(new Prefix(prefix.text() + deeper, prefix.depth() + 1));
                    }
                }
            }
        }
    }

    /** The scan's tick: send one request per interval, time out the hanging ones, finish when done. */
    private void scanTick(MeteorGame game) {
        long now = System.currentTimeMillis();
        if (now >= nextPayAtMs && !scanQueue.isEmpty()) {
            Prefix prefix = scanQueue.poll();
            int id = nextRequestId++;
            outstanding.put(id, prefix);
            requestedAt.put(id, now);
            String command = "/" + command() + " " + prefix.text();
            game.sendCommandSuggestion(id, command);
            nextPayAtMs = now + scanInterval.get();
        }
        if (!requestedAt.isEmpty()) {
            requestedAt.entrySet().removeIf(entry -> {
                if (now - entry.getValue() > REQUEST_TIMEOUT_MS) {
                    outstanding.remove(entry.getKey());
                    return true;
                }
                return false;
            });
        }
        if (scanQueue.isEmpty() && outstanding.isEmpty()) {
            finishScan();
        }
    }

    private void finishScan() {
        phase = Phase.IDLE;
        info("Scan complete - found " + found.size() + " players"
                + (capHits > 0 ? " | " + capHits + " caps, " + subdivisions + " subdivisions" : ""));
        Runnable listener = scanListener;
        if (listener != null) {
            scanListener = null;
            listener.run();
        }
        if (pendingPay != null) {
            String amountText = pendingPay;
            pendingPay = null;
            pay(amountText);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Paying.
    // ---------------------------------------------------------------------------------------------

    /** The amount the caller asked for, held while the scan that must run first finishes. */
    private @Nullable String pendingPay;

    /**
     * Pays the scanned players: validates the amount, queues who the last scan found minus
     * yourself, and pays one per delay. Returns null on success or the message the player sees.
     */
    public @Nullable String pay(String amountText) {
        if (phase == Phase.PAYING) {
            return "Already paying.";
        }
        if (delay.get() < 0 || delay.get() > 60_000) {
            return "Invalid delay (0-60000ms)";
        }
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null) {
            return "Player not available";
        }
        Range range = parseAmount(amountText == null ? "" : amountText.trim());
        if (range.error != null) {
            return range.error;
        }
        if (tabScan.get() && found.isEmpty() && phase != Phase.SCANNING) {
            // PE's auto-scan chaining: the payment resumes when the scan finishes.
            pendingPay = amountText;
            info("Starting TabScan first...");
            startScan();
            return null;
        }
        if (phase == Phase.SCANNING) {
            pendingPay = amountText;
            return null;
        }
        String selfName = selfName();
        List<String> players = new ArrayList<>();
        for (String name : found) {
            if (!name.equalsIgnoreCase(selfName)) {
                players.add(name);
            }
        }
        java.util.Collections.shuffle(players);
        if (players.isEmpty()) {
            return "No players to pay";
        }
        long min = range.min;
        long max = range.max;
        if (autoDivide.get()) {
            min = Math.max(1, min / players.size());
            max = Math.max(min, max / players.size());
        }
        amountMin = min;
        amountMax = max;
        payQueue.clear();
        payQueue.addAll(players);
        payIndex = 0;
        nextPayAtMs = 0;
        phase = Phase.PAYING;
        // The mod's line when its queue fills.
        info("Added " + players.size() + " players to the pay all queue.");
        return null;
    }

    /** Stops a pay run: the .payall stop and the cancel path. */
    public void stopPaying() {
        if (phase == Phase.PAYING) {
            phase = Phase.IDLE;
            payQueue.clear();
            payIndex = 0;
            info("Payall stopped.");
        }
        stopScan();
    }

    /** The full reset, when a run leaves anything running behind (PE's failsafe). */
    public void forceReset() {
        phase = Phase.IDLE;
        scanQueue.clear();
        outstanding.clear();
        requestedAt.clear();
        payQueue.clear();
        payIndex = 0;
        pendingPay = null;
        scanListener = null;
    }

    private void payTick(MeteorGame game) {
        long now = System.currentTimeMillis();
        if (now < nextPayAtMs) {
            return;
        }
        if (payIndex >= payQueue.size()) {
            // The mod ends quietly: the queue empties, the run is over.
            phase = Phase.IDLE;
            payQueue.clear();
            payIndex = 0;
            return;
        }
        String name = payQueue.get(payIndex);
        long value = amountMin == amountMax
                ? amountMin
                : amountMin + (long) (random.nextDouble() * (amountMax - amountMin + 1));
        payIndex++;
        // The mod's command template: <p> the player, <a> the amount, the leading slash stripped.
        String command = payCommand
                .get()
                .trim()
                .replace("<p>", name)
                .replace("<a>", String.valueOf(value))
                .replaceFirst("^/", "");
        game.sendChat("/" + command);
        info("Sent " + name + " " + value + ".");
        if (doubleSend.get() && payIndex <= payQueue.size()) {
            // PE's double send: the same payment again, one delay later, before the next player.
            payQueue.add(payIndex, name);
        }
        nextPayAtMs = now + delay.get();
    }

    // ---------------------------------------------------------------------------------------------
    // The tick.
    // ---------------------------------------------------------------------------------------------

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            // Leaving the world stops everything: PE stops the queue on disconnect.
            if (phase != Phase.IDLE) {
                forceReset();
            }
            return;
        }
        switch (phase) {
            case SCANNING -> scanTick(game);
            case PAYING -> payTick(game);
            case IDLE -> {}
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Parsing helpers, the mod's own rules.
    // ---------------------------------------------------------------------------------------------

    /**
     * The command word the scan probes: the template's first word, its slash stripped &mdash; the
     * template "/pay <p> <a>" probes "pay".
     */
    String command() {
        String text = payCommand.get().trim();
        int space = text.indexOf(' ');
        if (space >= 0) {
            text = text.substring(0, space);
        }
        while (text.startsWith("/")) {
            text = text.substring(1);
        }
        return text.isEmpty() ? "pay" : text;
    }

    /** A parsed amount: a floor and a ceiling, or the message the player sees. */
    record Range(long min, long max, @Nullable String error) {

        static Range ok(long min, long max) {
            return new Range(min, max, null);
        }

        static Range bad(String error) {
            return new Range(0, 0, error);
        }
    }

    /**
     * The amount the mod accepts: a number with a k, m, b or t tail, decimals allowed, or a
     * {@code min-max} range paying each player a random value between the two. PE's exact rules
     * and messages.
     */
    static Range parseAmount(String text) {
        if (text.contains("-")) {
            String[] parts = text.split("-", -1);
            if (parts.length != 2) {
                return Range.bad("Invalid range! Use: min-max");
            }
            Long min = shortNumber(parts[0].trim());
            Long max = shortNumber(parts[1].trim());
            if (min == null || max == null) {
                return Range.bad("Invalid range format!");
            }
            if (max < min || min < 1) {
                return Range.bad("Invalid range! max >= min >= 1");
            }
            return Range.ok(min, max);
        }
        Long value = shortNumber(text);
        if (value == null) {
            return Range.bad("Invalid amount!");
        }
        if (value < 1) {
            return Range.bad("Amount must be >= 1");
        }
        return Range.ok(value, value);
    }

    /** A number with a k, m, b or t tail, decimals allowed, or null when it doesn't read. */
    static @Nullable Long shortNumber(String text) {
        if (text.isEmpty()) {
            return null;
        }
        String digits = text;
        long scale = 1;
        if (digits.length() > 1) {
            switch (digits.charAt(digits.length() - 1)) {
                case 'k', 'K' -> {
                    scale = 1_000;
                    digits = digits.substring(0, digits.length() - 1);
                }
                case 'm', 'M' -> {
                    scale = 1_000_000;
                    digits = digits.substring(0, digits.length() - 1);
                }
                case 'b', 'B' -> {
                    scale = 1_000_000_000;
                    digits = digits.substring(0, digits.length() - 1);
                }
                case 't', 'T' -> {
                    scale = 1_000_000_000_000L;
                    digits = digits.substring(0, digits.length() - 1);
                }
                default -> {}
            }
        }
        try {
            double parsed = Double.parseDouble(digits);
            if (!Double.isFinite(parsed)) {
                return null;
            }
            return (long) (parsed * scale);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** The color codes gone: the tab answers carry the server's formatting. */
    static String cleanName(String raw) {
        return raw.replaceAll("\u00a7[0-9a-fk-or]", "").trim();
    }

    /** A name the server could have as a player: PE's rules, selector words and Geyser lengths in. */
    static boolean isValidPlayerName(@Nullable String name) {
        if (name == null) {
            return false;
        }
        if (NOT_PLAYERS.contains(name.toLowerCase(Locale.ROOT))) {
            return false;
        }
        boolean geyser = name.startsWith(".");
        if (geyser ? (name.length() < 4 || name.length() > 17) : (name.length() < 3 || name.length() > 16)) {
            return false;
        }
        return name.matches("^\\.?[a-zA-Z0-9_][a-zA-Z0-9_]*$");
    }

    /** The names the scan never queues, whatever they parse as. */
    static Set<String> rejectedNames() {
        return NOT_PLAYERS;
    }

    /** Yourself, as the entity list sees it: the player standing exactly where you are. */
    private String selfName() {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null) {
            return "";
        }
        for (EntityView entity : game.entities()) {
            if (entity.isPlayer() && entity.distanceTo(self.x(), self.y(), self.z()) < 1.0) {
                return entity.name();
            }
        }
        return "";
    }

    /** The amount a run pays, as the start line describes it. */
    static String describe(Range range, long min, long max) {
        return min == max ? String.valueOf(min) : min + "-" + max;
    }

    /** The prefixes one scan covers: blank, a-z, 0-9, underscore, dot. */
    static final String[] SCAN_PREFIXES = buildPrefixes();

    private static String[] buildPrefixes() {
        List<String> prefixes = new ArrayList<>();
        prefixes.add("");
        for (char c = 'a'; c <= 'z'; c++) {
            prefixes.add(String.valueOf(c));
        }
        for (char c = '0'; c <= '9'; c++) {
            prefixes.add(String.valueOf(c));
        }
        prefixes.add("_");
        prefixes.add(".");
        return prefixes.toArray(new String[0]);
    }

    /** A Set of the found names, for the command's listing. */
    Set<String> foundNames() {
        return new HashSet<>(found);
    }
}
