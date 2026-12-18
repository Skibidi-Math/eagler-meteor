# Build Height

Interacts with objects at the build limit. Status: PARTIAL (needs the physics/packet-field hook family, P-16).

Mirrors Meteor's `BuildHeight` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/BuildHeight.java).

## What works

- Listens for the outgoing `ServerboundUseItemOnPacket` so the wiring is live; the listener costs nothing until the rewrite exists. Meteor's module has no settings either.

## Gaps

- Meteor rewrites the packet's `BlockHitResult` from `up` to `down` when the hit sits at or above the build height (its `BlockHitResultAccessor`). `PacketEvent` carries the packet's name only, so the port can't read the hit position or flip the direction until the packet-field hooks (P-16 family) land.

## Testing

At the top of the world, place a block on the underside of the ceiling with the module on: nothing changes until the hook lands, by design. After it, the click should succeed where vanilla misses.
