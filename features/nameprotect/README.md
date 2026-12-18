# Name Protect

Hide your player name in chat.

Mirrors Meteor's `NameProtect` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/NameProtect.java).

## What it does

Messages coming from the server, and the ones you send, have your name swapped for the
replacement before they're shown or sent, Meteor's client-side name replacement — wired through
the port's chat receive and send events with `ChatEvent.setMessage`.

## Port status: PARTIAL

The chat replacement works. Gaps: there is no read of your own session name on the facade yet
(session and skin access, docs/meteor/PATCHES.md, P-44), so the `username` setting must match
your in-game name, and it stays empty (no replacement) until filled — the settings screen can't
render StringSetting yet either, so edit it in the config file. `skin-protect` stands by for the
same hook: making other players render as Steve needs the client's skin layer.

## Testing

On your own server: set `username` to your account name in the config, enable the module, and
have someone say your name — you see the replacement while they see the real one. Send a message
containing your name and confirm the server-side log shows the replacement.

## Known limitation

The port can't read the session's username (P-44), so the module depends on the setting being
filled by hand; the default is empty, which disables the replacement entirely.
