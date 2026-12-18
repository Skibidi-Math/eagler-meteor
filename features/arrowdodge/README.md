# Arrow Dodge

Moves you out of incoming projectiles.

Mirrors Meteor's `ArrowDodge` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/ArrowDodge.java).

## Port status

Works: client-side projectile simulation (drag and gravity per step, raycast stop, bounded by simulation-steps), a threat check against your feet and head at the distance-check radius, and a shuffled dodge over the eight horizontal directions validated against simulated points, open landing cells and the ground check; velocity move mode via setVel.
Gaps: the simulator is simpler than Meteor's (long shots drift a block or two); ignore-own is a spawn-box heuristic until the projectile-owner read lands (P-30); packet move mode falls back to velocity (needs P-26); no armor-aware danger weighting (P-25).

## Testing

Have another player shoot arrows at you with Arrow Dodge on: you should sidestep before impact. Toggle ground-check off to dodge into the air.
