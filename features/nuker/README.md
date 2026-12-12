# Nuker

Breaks every block around you. Status: PARTIAL (marks, turns and swings; the destroy sequence needs mining control, P-41).

Mirrors Meteor's `Nuker` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Nuker.java).

## What works

- Shape scan (sphere with range, uniform cube) into a reusable bounded list, sorted by the chosen order (closest, furthest, top down); up to the per-tick cap get a PRIORITY_HIGH rotation and a swing each active tick, paced by the delay. Flatten stays above the floor line, Smash takes only hardness-0 blocks, and the best target is boxed on the world canvas.

## Gaps

- Meteor sends the destroy sequence itself (legit or packet mode) and zeroes the game's breaking cooldown; those need the mining-control hook (P-41, Meteor's `ClientPlayerInteractionManagerMixin` plus its `BlockBreakingCooldownEvent`). The block blacklist becomes the mode filters until list settings exist; interact mode needs the same hook as packet mine.

## Testing

On your own server (creative for a clean test): enable the module in a dirt field; the nearest blocks are marked and your server-side rotation snaps to each. After P-41 the marked blocks should fall at the configured pace without you touching the mouse.
