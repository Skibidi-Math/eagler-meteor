# Anchor Aura

Places, charges and detonates respawn anchors where anchors explode.

Mirrors Meteor's `AnchorAura` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AnchorAura.java).

## Port status

Works: disables in the Nether; ranks cells around you for place (replaceable, non-air-place when air-place is off, no entity inside) and break (existing anchors) by anchor blast damage (BED_POWER) with min-damage, max-self-damage and anti-suicide gates; charges an uncharged anchor with glowstone from the hotbar, then detonates with any other item, with charge/break delays and swap-back; rotations, walls ranges and a box render included.
Gaps: the anchor's charge count is not readable (block-state properties, P-29) so the module tracks its own charge state, which drifts if another client charges the anchor; armor-aware damage needs P-25; pause-on-CA is not ported.

## Testing

On an Overworld server, give yourself respawn anchors and glowstone, enable Anchor Aura near another player: it should place an anchor, charge it, and detonate it.
