# Auto Trap

Traps a player in a box of obsidian.

Mirrors Meteor's `AutoTrap` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AutoTrap.java).

## Port status

Works: nearest player targeting, top modes Full/Top/Face and bottom modes Platform/Full/Single around the target's feet cells, place-range and walls-range checks via raycast, furthest-first ordering, delay and blocks-per-tick, obsidian-family hotbar switch, self-toggle.
Gaps: the block whitelist is the fixed obsidian family, target priority is nearest-only (lowest-health needs health sorting on top of the entity list), the render overlay is dropped, and the entity-box intersection check is approximated.

## Testing

Stand near another player and enable AutoTrap: a box should form around them, top first, and the module should toggle off when done.
