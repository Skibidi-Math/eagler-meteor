# AutoMend

Automatically mends your tools from your offhand.

Mirrors Meteor's `AutoMend` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoMend.java).

## What it does

While the offhand holds an item that still has damage to mend, the module waits. Once it's fully
repaired — or holds something without mending and `force` says so — the next damaged item with
mending from the hotbar and main inventory is swapped into the offhand. The blacklist (comma
separated item ids) is never mended. With `auto-disable` the module turns itself off once
everything is mended, putting the offhand's item away first.

## Port status: FULL-ish

Everything works through the slot views: the mending check reads the slot's enchantment list,
the damage read drives the wait, and `swapSlots` does the move. The blacklist is one
StringSetting until text lists render (the settings screen can't edit it yet).

## Testing

On your own server: hold a damaged mending pickaxe in the offhand and XP bottles in the hotbar
(or an EXP Thrower) — when the pickaxe finishes mending, the next damaged tool swaps in. Enable
auto-disable with nothing damaged left and confirm the module turns itself off.
