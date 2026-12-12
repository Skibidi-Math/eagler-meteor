# Anti Anchor

Blocks Anchor Aura by slabbing over your head.

Mirrors Meteor's `AntiAnchor` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AntiAnchor.java).

## Port status

Works: when a respawn anchor sits two cells above you with an open cell between, places a slab (any hotbar id ending in _slab) into that middle cell with server-side rotations.
Gaps: slab detection is by item-id suffix (Meteor asks the block class); the anchor's charge count is not readable (block-state properties, P-29), so the module acts purely on position; no render.

## Testing

Have another player run Anchor Aura at you with Anti Anchor on: a slab should appear between you and the anchor before it charges.
