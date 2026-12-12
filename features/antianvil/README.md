# Anti Anvil

Blocks Auto Anvil drops by placing under the falling anvil.

Mirrors Meteor's `AntiAnvil` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AntiAnvil.java).

## Port status

Works: scans the column above your head for an anvil with a replaceable cell under it and fills that cell with obsidian clicked against a solid neighbour, up to the configured height, with server-side rotations.
Gaps: Meteor bounds the scan by the game's interaction range and the port uses a setting; the spawn packet cannot be cancelled safely (cancelling by type name would cancel every entity spawn), so packet-level blocking waits for a typed spawn hook (P-30).

## Testing

Have another player run Auto Anvil at you with Anti Anvil on: obsidian should appear under each falling anvil.
