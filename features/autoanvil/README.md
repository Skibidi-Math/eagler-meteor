# Auto Anvil

Drops anvils on a player to grind their helmet away.

Mirrors Meteor's `AutoAnvil` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AutoAnvil.java).

## Port status

Works: nearest-player targeting, anvil placement into the cells above the target's head from the configured height down (skipping cells the column blocks), place-at-feet drops a button or pressure plate into the target's cell, delay, multi-place, server-side rotations.
Gaps: toggle-on-break needs the entity armor read (P-25) and is off; the anvil screen is not cancelled (no screen-open hook); buttons and plates need a solid neighbour like any facade placement.

## Testing

Have another player stand nearby with a helmet, enable Auto Anvil with anvils in your hotbar: anvils should drop onto them and a plate should appear at their feet.
