# Command Host

Handles the port's chat commands.

Mirrors Meteor's `CommandHost` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/CommandHost.java).

## What it does

The port's command entry point, always on: every message the player sends goes through
`Commands.dispatch`, the ones starting with the prefix (`.`) run a command and never reach the
server, and the rest pass through as plain chat. The dispatcher's built-in commands are
registered once when the host enables: `.help [command]`, `.toggle <module>`, `.modules`,
`.bind <module> <key>`, and `.friends <add|remove|list|clear> [name]`. Feedback lands as corner
messages under the Commands title.

## Port status: FULL

Works end to end through the chat-send event, the dispatcher and the port's context: argument
parsing from a simple whitespace split, guarded game access (commands that need a world say so
rather than crash), and the module system for toggles and binds. No gaps known; the host costs
one prefix check per sent message.

## Testing

On your own server: type `.help` in chat — the command list answers locally and nothing reaches
the server. Try `.toggle killaura`, `.modules`, `.bind killaura B`, `.friends add Steve`,
`.friends list` and `.friends remove Steve`. Send a plain message and confirm it still goes
through, and confirm an unknown command (`.nope`) errors locally.
