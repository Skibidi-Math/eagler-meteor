# Discord Presence

Shows what you're playing on Discord. Status: PARTIAL (impossible in the browser; honest stub).

Mirrors Meteor's `DiscordPresence` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/DiscordPresence.java).

## What the port does

- Nothing, deliberately. Meteor talks to the local Discord client over an IPC pipe; a browser page has no local sockets, no process access, and no way to open that pipe. The module exists so the port's module list matches Meteor's 1:1, subscribes to nothing, and never throws - enabled or disabled, in a world or on the title screen.

## Gaps

- All of it, permanently on the web build: local IPC is outside the sandbox. A desktop Incari build could grow it by speaking Discord's IPC from the launcher process, which is a platform decision, not a module one.

## Testing

Toggle the module: nothing happens anywhere, no console noise, no errors - that is the contract. The README exists to explain why.
