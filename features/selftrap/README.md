# Self Trap

Places blocks above your head to stop face-place damage.

Mirrors Meteor's `SelfTrap` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/SelfTrap.java).

## Port status

Works: top modes AntiFacePlace/Full/Top/None and bottom Single/None around your own body, one placement per delay tick with the obsidian family, gentle centering, turn-off after the last position fills, server-side rotations.
Gaps: the block whitelist is fixed, the render overlay is dropped, and centering nudges your motion instead of Meteor's packet-level centering (P-26).

## Testing

Enable SelfTrap while standing in a hole: the cells above your head should fill with obsidian and the module should turn itself off.
