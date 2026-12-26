# Packet Logger

Logs the packets you name, in either direction. Status: FULL.

Mirrors Meteor's `PacketLogger` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/PacketLogger.java) and DupersUnited's own five-toggle one (Signs, GuiOpen, GuiClose, GuiClick, GuiUpdates, all on as it ships them, the mod's friendly names: "Sent Click Window Packet", "Received Inventory"). The payload details after each friendly name ([Slot: N, Item: X]) don't carry - the packets are opaque to the port; show-packet-data's toString is the closest.

## What works

- Two comma-separated type-name lists (received and sent) matched against `PacketEvent.typeName()` by fragment; a match logs one chat line in Meteor's shape, `[HH:mm:ss.SSS] <- S2C TypeName (#3)` received, `-> C2S` sent, with the settings Meteor carries: show timestamp (on), show count (on), show packet data (off, appends the packet's own toString), show summary (on), log to chat (on).
- Turning the module off prints Meteor's summary: `--- SUMMARY ---`, the total, then one line per type, most counted first, two-space indent. With log to chat off, nothing logs and nothing counts - Meteor returns before counting when no channel is on.
- Filtering only, never cancelling; exact family fragments (`ServerboundMovePlayerPacket` covers `Pos`, `PosRot`, `Full`) or full names narrow to one kind.

## Gaps

- Meteor's file logging (log to file, flush interval, max file sizes) has no counterpart: the browser's file storage belongs to the framework's config layer, not modules. The lists are text settings (profile config until text rows render).

## Testing

Put `ServerboundMovePlayerPacket` in the C2S list and enable: every movement packet you send logs a `-> C2S` line with a rising count. Turn it off: the summary prints, most-counted first. Toggle log to chat off, mine for a moment, turn the module off again: no lines and an empty summary, because nothing counted. Cancel a cosmetic received packet is the canceller's job - this module only logs.
