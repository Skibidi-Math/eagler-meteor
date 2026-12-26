# Auto Login

Registers and logs you in on auth servers by itself. Status: FULL.

Mirrors DupersUnited's AutoLogin (wtf.dupers.dupersunited.modules.glitcha.AutoLoginModule).

## What works

- A server's chat line naming `/register` (or `/reg`) with `Auto Register` on answers `/register <pw> <pw>`; a line naming `/login` (or `/log`) with `Auto Login` on answers `/login <pw>`, the same tick the prompt arrives, the mod's own regexes (`(?i)/reg(?:ister)?\b`, `(?i)/log(?:in)?\b`) and no delay.
- The password is per server: the `Password` setting's text when you set one (shared on purpose), else a twelve-character letters-and-digits password generated on the first register prompt and saved in the profile.
- A login prompt with no password yet says `Weird? No saved password found for <name>` instead of sending anything; the other lines are the mod's too: `Registered account <name> with saved password.`, `Logging in as <name>.`

## Gaps

- The mod keys passwords by account name, across every server. The port keys them by server, so one server never gets another's password.
- Saved passwords are plain text in the profile, as they are in the mod's `autologin.json`. They belong to the profile, and resetting the module's settings from the settings screen forgets them.

## Testing

On a server with AuthMe: the register prompt appears, `/register <pw> <pw>` goes out the same tick, `Registered account <name> with saved password.` shows. Rejoin: the login prompt comes and `/login <pw>` answers it, `Logging in as <name>.` On a server without auth: nothing fires - the regexes only match a prompt that names the command.
