# Packet Canceller

Drops the packets you name, in either direction. Status: FULL.

Mirrors Meteor's `PacketCanceller` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/PacketCanceller.java).

## What works

- Two comma-separated type-name lists (received and sent) matched against `PacketEvent.typeName()` by fragment; a packet whose class name contains a listed fragment is cancelled before it's sent or applied. Fragment matching keeps `ServerboundMovePlayerPacket` covering `Pos`, `Rot`, `PosRot` and `StatusOnly` with one entry; full class names give exact behavior.

## Gaps

- The lists are text settings (profile config until the settings screen renders text rows). Cancelling game-critical packets (movement, keep-alive) disconnects you - that's the point, use it on your own server.

## Testing

Put `ServerboundMovePlayerPacket` in the C2S list and enable: you should freeze on the server while the client keeps running (then clear it before you get kicked). Cancel a cosmetic received packet (`ClientboundEntityEventPacket`) and watch hearts/sparks vanish.
