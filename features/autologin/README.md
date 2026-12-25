# Auto Login

Registers and logs you in on auth servers by itself. Status: FULL.

Mirrors DupersUnited's AutoLogin (wtf.dupers.dupersunited.modules.glitcha.AutoLoginModule).

## What works

- A server's chat line naming `/register` (or `/reg`) with `Auto Register` on answers `/register <pw> <pw>`; a line naming `/login` (or `/log`) with `Auto Login` on answers `/login <pw>`, the same tick the prompt arrives, the mod's own regexes (`(?i)/reg(?:ister)?\b`, `(?i)/log(?:in)?\b`) and no delay.
- The password is per server: the `Password` setting's text when you set one (shared on purpose), else a twelve-character letters-and-digits password generated the first time the server asks and kept for the session keyed by the address - the mod's `SecureRandom` alphabet, its length, its per-account memory narrowed to per-server (the port's accounts are the browser's).
- A login prompt with no password yet says `Weird? No saved password found for <name>` instead of sending anything; the other lines are the mod's too: `Registered account <name> with saved password.`, `Logging in as <name>.`

## Gaps

- The mod stores its passwords in a config file; the port keeps the generated ones in session memory and forgets them when the page closes. Set the `Password` setting to keep one across sessions.
- The mod keys per account name; the port's per-server key covers the one account a browser session plays.

## Testing

On a server with AuthMe: the register prompt appears, `/register <pw> <pw>` goes out the same tick, `Registered account <name> with saved password.` shows. Rejoin: the login prompt comes and `/login <pw>` answers it, `Logging in as <name>.` On a server without auth: nothing fires - the regexes only match a prompt that names the command.
