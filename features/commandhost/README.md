# Command Host

Handles the port's chat commands.

Mirrors Meteor's command gate (the ClientPacketListenerMixin that intercepts sendChat before brigadier); the port wraps it in a module so the always-on listener has a toggleable home like Meteor's own shape.

## What it does

The port's command entry point, always on. The vendor hook (patches/meteor/0228, in
`ClientPacketListener.sendChat`) routes every outgoing message through
`MeteorGameViews.chatSend`: a message starting with the prefix (`.`) runs its command and is
never sent or fired as a `CHAT_SEND` event (Meteor: a prefixed message is not a
SendMessageEvent); everything else goes out untouched. The CHAT_SEND listener here is the
fallback path and the re-entrancy guard in `Commands.dispatch` keeps a command from running
twice.

The dispatcher's commands, registered once when the host enables: `.help [command]`,
`.toggle <module> [on|off]` (`.t`), `.modules` (`.features`), `.bind <module> <key>`,
`.binds`, `.friends <add|remove|list|clear> [name]`, `.commands`, `.settings <module>
[setting] [value]` (`.s`), `.fov <1-180>`, `.gamemode <mode>` (`.gm`), `.say <message>`,
`.disconnect [reason]` (`.dc`), `.rotation <set|add> <direction|pitch> [yaw]`,
`.waypoint <list|add|delete|toggle> [name]` (`.wp`), `.profiles
<list|load|create|delete> [name]`, `.drop <hand|offhand|hotbar|inventory|armor|all>`,
`.reset <module|all> [setting]`, `.vclip <blocks>`, `.hclip <blocks>`, `.dismount`,
`.give <item> [amount]`, `.wasp`, `.server`. Feedback lands in the chat HUD as grey
`[Meteor]` lines (errors in red), Meteor's channel.

## Port status: FULL

Works end to end through the vendor gate, the dispatcher and the port's context: argument
parsing from a simple whitespace split, guarded game access (commands that need a world say so
rather than crash), and the module system for toggles, binds, profiles and waypoints. Known
gaps against Meteor: no brigadier (flat usage lines instead of argument trees), no chat
suggestions while typing a command, and no Starscript in `.say`
(docs/meteor/PORT-STATUS.md, the parity backlog).

## Testing

On your own server: type `.help` in chat — the command list answers locally and nothing reaches
the server. Try `.toggle killaura`, `.toggle killaura off`, `.modules`, `.bind killaura B`,
`.friends add Steve`, `.friends list` and `.friends remove Steve`, `.settings speedmine`,
`.settings speedmine range 6`, `.waypoint add home`, `.waypoint list`, `.profiles`, `.say hi`,
and confirm an unknown command (`.nope`) errors locally in red. Send a plain message and
confirm it still goes through, and `.say .help` sends the literal text `.help` to the server
instead of running the command.
