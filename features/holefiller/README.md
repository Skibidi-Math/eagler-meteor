# Hole Filler

Fills the safe holes around you so nobody can hide in one.

Mirrors Meteor's `HoleFiller` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/HoleFiller.java).

## Port status

Works: scans a horizontal radius around your feet for single holes (blast-resistant walls and floor, air above) and, with doubles, adjacent pairs; smart mode only fills holes a target stands in or walks toward (with movement prediction, ignore-safe, only-moving), delay and blocks-per-tick, obsidian-family hotbar switch, optional rotations.
Gaps: the block list is fixed, the force-fill keybind and render are dropped, and blast resistance is approximated from hardness (obsidian family and bedrock count) because the facade lacks the resistance read (P-29).

## Testing

Dig a 1x1 and a 1x2 hole, have another player stand in one, and enable Hole Filler: the occupied holes should fill with obsidian.
