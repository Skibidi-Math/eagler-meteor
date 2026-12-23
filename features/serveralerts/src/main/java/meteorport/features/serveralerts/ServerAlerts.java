package meteorport.features.serveralerts;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.commands.Command;
import meteorport.commands.Commands;

/**
 * Server Alerts: warns you about flagged servers before joining, DupersUnited's ServerAlerts (its
 * hall of shame).
 *
 * <p>The mod fetches DupersUnited's flagged-server list (the hall of shame, a JSON of hosts and
 * the translation-key exploits they run), keeps it ten minutes, and shows a warning screen when
 * the multiplayer list or a direct connect names a host on it. The port reads a bundled copy of
 * that list (fetched at port time, refreshed with the client's updates) and warns on join: the
 * host, and the exploits it's flagged for. The live fetch is the browser's job, not the port
 * module's, so a server flagged after this build ships warns on the next update.
 *
 * <p>A host matches itself, or a subdomain of itself, either direction &mdash; the mod's rule
 * ({@code host.endsWith("." + listed) || listed.endsWith("." + host)}).
 */
public final class ServerAlerts extends MeteorModule {

    /** The bundled hall of shame: host, and what it's flagged for. One line each. */
    static final String[] SHAME = {
        "cytooxien.net|Translation Key, Fingerprinting, Local HTTP Request",
        "mc.blockgame.info|Translation Key",
        "minevn.net|Translation Key",
        "mcpvp.club|Translation Key",
        "donutsmp.net|Translation Key",
        "play.ccnetmc.com|Translation Key",
        "netherite.gg|Translation Key",
        "play.firemc.fun|Translation Key",
        "applemc.fun|Translation Key",
        "hugosmp.net|Translation Key",
        "pixel-mc.net|Translation Key",
        "boholsmp.ultramc.co|Translation Key",
        "stray.gg|Translation Key",
        "fyresmp.net|Translation Key",
        "pvphub.me|Translation Key",
        "unstableevents.net|Translation Key",
        "playunstable.net|Translation Key",
        "uneasyvanilla.com|Translation Key",
        "play.vanillaplus.net|Translation Key",
        "pvpparadise.net|Translation Key",
        "play.dgnetwork.in|Translation Key",
        "play.enchantedmc.net|Translation Key"
    };

    /** On as the mod ships it, until a profile says otherwise. */
    public ServerAlerts() {
        super("serveralerts", "Server Alerts", "Warns you about flagged servers before joining.", MeteorCategory.MISC);
        setEnabled(true);
        on(Events.JOIN, (JoinListener) this::onJoin);
        Commands.register(new Command(
                "serveralerts",
                "serveralerts [host]",
                "Checks a host against the hall of shame, or says the joined server's verdict.",
                this::onCommand));
    }

    private void onJoin(String server) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        String address = game.serverInfo();
        if (address.isEmpty()) {
            return;
        }
        Flag flag = lookup(address);
        if (flag != null) {
            warn(address, flag);
        }
    }

    private void warn(String address, Flag flag) {
        MeteorGame game = meteor();
        if (game != null) {
            game.chatLine("ServerAlerts", address + " is on DupersUnited's hall of shame.", true);
            game.chatLine("ServerAlerts", "Flagged for: " + flag.exploits(), true);
            game.chatLine("ServerAlerts", "The server runs exploits that can ban you. Play careful.");
        }
    }

    private void onCommand(Command.Context context) {
        String host = context.args().isEmpty()
                ? (meteor() == null ? "" : meteor().serverInfo())
                : context.args().get(0);
        if (host.isEmpty()) {
            context.error("No server to check.");
            return;
        }
        Flag flag = lookup(host);
        if (flag == null) {
            context.info(host + " isn't on the hall of shame.");
        } else {
            context.error(host + " is flagged: " + flag.exploits());
        }
    }

    /** The host's flag, or null when it's not listed. */
    record Flag(String host, String exploits) {}

    /** Looks a host up: itself, or a subdomain either way, the mod's rule. */
    static Flag lookup(String address) {
        String host = normalise(address);
        if (host.isEmpty()) {
            return null;
        }
        for (String line : SHAME) {
            int bar = line.indexOf('|');
            String listed = line.substring(0, bar);
            String exploits = line.substring(bar + 1);
            if (host.equals(listed) || host.endsWith("." + listed) || listed.endsWith("." + host)) {
                return new Flag(listed, exploits);
            }
        }
        return null;
    }

    /** Lowercase, one port stripped (the mod's normalise). */
    static String normalise(String raw) {
        String s = raw.toLowerCase(java.util.Locale.ROOT).trim();
        int colon = s.lastIndexOf(':');
        if (colon != -1 && s.indexOf(':') == colon) {
            s = s.substring(0, colon);
        }
        return s;
    }
}
