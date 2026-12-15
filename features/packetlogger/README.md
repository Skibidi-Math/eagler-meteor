# Packet Logger

Logs the packets you name, in either direction. Status: FULL.

Mirrors Meteor's `PacketLogger` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/PacketLogger.java).

## What works

- Two comma-separated type-name lists (received and sent) matched against `PacketEvent.typeName()` by fragment; matching packets are logged through the port's shared log (`meteorport.MeteorModule.LOG`) with their direction and type name, at the rate they arrive. Filtering only, never cancelling.

## Gaps

- Packet bodies aren't printable - `PacketEvent` carries the game's packet object as opaque, so the log shows the type name only (Meteor logs the object's toString, which the port has no access to). The lists are text settings (profile config until text rows render).

## Testing

Put `ServerboundMovePlayerPacket` in the C2S list and walk around: the log should fill with one line per movement packet, nothing more. Clear the list and the logging stops.
