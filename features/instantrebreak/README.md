# Instant Rebreak

Instantly re-breaks blocks in the same position.

Mirrors Meteor's `InstantRebreak` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/InstantRebreak.java).

## What it does

The module remembers the last block you broke (position and face from the break events, the face
from the crosshair) and, once the `delay` allows and that cell holds the same block again,
re-mines it without looking at it: the port turns toward the block in the movement packets,
sends an interaction against the remembered face, and keeps the block's break going as the cell
cycles. `only-pick` restricts it to pickaxe holds; the overlay keeps Meteor's box and colors.

## Port status: PARTIAL

Meteor sends the game's own finish-breaking and punch packets, which restart the break
server-side in one round trip. The facade has no attack-block action (docs/meteor/PATCHES.md,
P-41 mining control), so the port re-mines through a use action against the block (harmless
against plain blocks) plus its swing; the real restart needs the hook.

## Testing

On your own server: break a crop or a quickly-regrowing block and confirm the module attacks
the same cell again after the delay, with the box drawn on it. Toggle rotate off and confirm
your view doesn't move while the re-break still lands server-side.
