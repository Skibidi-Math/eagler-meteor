# Auto Sign

Writes the same text on every sign you open. Status: PARTIAL (needs sign-edit hook P-21).

Mirrors Meteor's `AutoSign` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoSign.java).

## What works

- Detects a sign edit screen (`self().openScreen()`), remembers it for the session, and reports once that the writing waits for the hook. The four line settings are stored and are what the replay will send.

## Gaps

- Meteor cancels the sign screen and sends `ServerboundSignUpdatePacket` with the remembered lines at once; the port can see the screen but neither writes its fields nor sends the packet, which needs the sign-edit hook (P-21). Text settings don't render in the settings screen yet (profile config until then).

## Testing

Place a sign and open it with the module on: a one-time notice appears and the vanilla editor still works. After P-21, the first sign you write is remembered and later signs are written from the settings without a screen.
