# Burrow

Clips a block into the cell you stand in.

Mirrors Meteor's `Burrow` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/Burrow.java).

## Port status

Works: validates replaceable feet cell, blast-resistant hole (only-in-hole) and headroom, jumps, and places the chosen block (ender chest, obsidian family, anvil or held) into your cell as you rise past the trigger height; instant mode fires earlier; rotates onto the block below.
Gaps: instant mode's packet lift and rubber-band (four fabricated move packets plus a teleport) need hook P-26 and are replaced by a plain jump-and-place; the Timer speed override is not referenced (no cross-module hook); the packet-place sequence is the facade's useBlock.

## Testing

Stand in a hole with ender chests, enable Burrow: it should jump and clip the chest into your cell. With instant off it waits for the rise; the rubber-band comes with P-26.
