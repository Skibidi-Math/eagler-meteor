# Auto Reconnect

Automatically reconnects when disconnected. Status: PARTIAL (detects and reports; the join flow needs hook P-22).

Mirrors Meteor's `AutoReconnect` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/AutoReconnect.java).

## What works

- Remembers the last server address on `Events.JOIN`, marks the leave on `Events.LEAVE`, and reports the disconnect with what it would have done (the delay setting's countdown). Nothing throws.

## Gaps

- The substance: Meteor captures `ServerConnectBeginEvent` for the address, injects a countdown and a reconnect button into the disconnect screen, and rejoins after the delay (its `DisconnectedScreenMixin`, the hide-buttons toggle). Joining is the game's own flow; the port needs the reconnect-screen/join hook (P-22) before the automatic rejoin works.

## Testing

Join a server, pull your own connection (router off or the server stopped): a message should name the server and the countdown it would have run. After P-22 the client should rejoin itself after the delay.
