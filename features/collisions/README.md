# Collisions

Adds collision where the game has none. Status: PARTIAL (approximations until the collision-shape hook, P-20).

Mirrors Meteor's `Collisions` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Collisions.java).

## What works

- Unloaded chunks: the move listener zeroes the step's horizontal motion when the destination chunk isn't loaded, and the packet listener drops `ServerboundMovePlayerPacket`s while your own chunk is unloaded.
- Magma, approximated: when a step would sink your feet into a magma cell from above, the vertical motion is held at 0 so you rest on the block top (no onGround flag, so no normal jumping off it).

## Gaps

- Meteor reshapes per-block collision boxes through `CollisionShapeEvent` from its world collision mixins: the make-blocks-solid list, the true magma top, and world-border removal all need that hook (P-20). The magma toggle reports the approximation's limits.

## Testing

Enable unloaded chunks and walk toward the edge of loaded terrain: you should stop at the edge and movement packets stop while inside one. Turn magma on and hover over a magma block: no sinking, no burning.
