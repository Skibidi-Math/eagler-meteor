# Name Changer

DupersUnited's NickModule (NameChanger) Status: FULL.

Mirrors DupersUnited's NickModule (NameChanger).


## What works

- Incoming chat that names you shows the nickname instead - the mod's rewrite, on the chat hook the port has.
- `Censor` keeps the first two letters and stars the rest; `&` in the nickname means the code mark, the mod's rewrite; `OnlyIngame` rewrites only while a world is joined.

## Gaps

- The tab list, name tags and skins are render-layer (PATCHES P-44, the session read NameProtect waits on too), so they keep the server's name until that hook lands.
