# AutoReplenish

Automatically refills items in your hotbar, main hand, or offhand.

Mirrors Meteor's `AutoReplenish` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoReplenish.java).

## What it does

The port keeps what last tick's hotbar and offhand held. When a tracked stack drops to `min-count`
or empties, the biggest matching stack from the main inventory (and the hotbar itself when
`search-hotbar` is on) is swapped into its place, one slot per `delay` ticks. Unstackable items
are replaced when the setting is on, matched on their enchantments when `same-enchants` is. The
excluded list (comma separated item ids) is never replenished.

## Port status: FULL-ish

Tracking, search and the swaps work. Gaps: the facade's swap stands in for Meteor's inventory
move (the two stacks trade places instead of merging), and stackability is judged by the item
being damageable — undamageable unstackables like buckets aren't tracked as such until item data
is on the facade (docs/meteor/PATCHES.md, P-28). The excluded list is one StringSetting until
text lists render.

## Testing

On your own server: throw a stack of blocks until the hotbar stack hits the minimum — the main
inventory's biggest stack moves in. Empty a hotbar slot entirely and confirm the refill. Wear an
enchanted pickaxe out with same-enchants on and confirm only a matching one replaces it.
