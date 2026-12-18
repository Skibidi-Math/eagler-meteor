# Server Spoof

Pretends to be a vanilla client. Status: PARTIAL (guarded; needs the connection-layer hook, P-24).

Mirrors Meteor's `ServerSpoof` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/ServerSpoof.java).

## What works

- The settings (spoof brand + brand string, spoof resource pack, block channels + keyword list) and the accessors the hook reads: `brandToReport()`, `acceptResourcePacks()`, `blockedChannelKeywords()`. No listeners, no throws; the module costs nothing while the hook is missing.

## Gaps

- All three behaviors live in the connection layer below the port's events: the brand is written at handshake (`ClientConnectionMixin`), the resource-pack answer is the game's own screen flow, and plugin channels are custom payloads `PacketEvent` can't name or edit. The spoofing hook (P-24) carries these settings the day it lands.

## Testing

Nothing changes in game until P-24, by design. After it: join a server that shows client brands and the server should see `vanilla`; a resource-pack push should be answered with acceptance without loading anything.
