package meteorport.features.discordpresence;

import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Discord Presence: shows what you're playing on Discord.
 *
 * <p>Meteor talks to the local Discord client over an IPC pipe: it keeps a connection to the
 * pipe open while the game runs and updates the activity string (server, dimension, health)
 * as the player moves, throttled to Discord's own rate limits. A browser page has no local
 * sockets, no process access, and no way to open that pipe, so none of this can run on the
 * web build - and the module says so instead of pretending.
 *
 * <p>The module is the port's 1:1 coverage stub: it subscribes to nothing, allocates nothing,
 * and never throws, enabled or disabled, in a world or on the title screen. A desktop Incari
 * build could grow it by speaking Discord's IPC from the launcher process - a platform
 * decision, not a module one - and would read nothing from this class either.
 */
public final class DiscordPresence extends MeteorModule {

    public DiscordPresence() {
        super("discordpresence", "Discord Presence", "Shows what you're playing on Discord.", MeteorCategory.MISC);
        // No listeners, deliberately: local IPC is outside the browser's sandbox on every event
        // the framework fires, so there is no honest half-measure to ship - the contract is
        // that toggling this module changes nothing anywhere and reports no errors.
    }
}
