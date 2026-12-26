# Drop All

Drops every item in your inventory, one slot at a time. Status: FULL.

Mirrors DupersUnited's InvDrop module (wtf.dupers.dupersunited.modules.misc.InvDropModule).

## What works

- The walk: every `Delay (ms)` (500 by default, 0-1000) the next non-empty slot's whole stack goes on the ground, empty slots skipped without spending the delay. The hotbar goes first, then the main inventory; `Hotbar Only` stops after the hotbar.
- The drop is the mod's own packet: a THROW container click with button 1 on your inventory menu's slot for it (the menu's order - the hotbar at 36-44, armor at 5-8, the offhand at 45 - is mapped), so the server sees exactly what a stack-throw click sends.
- The ending is the mod's: when the walk reaches the end, `Drop Armour`'s four rows and `Drop Offhand`'s slot all go in one tick, and the module turns itself off. `Hotbar Only` skips the armor even when `Drop Armour` is on, as the mod does.

## Gaps

- The mod pauses silently while its player is gone and resumes; the port turns itself off instead (the same choice Click Slot makes).
- Empty main slots still cost a walk step on the tick they're found; only the drops wait for the delay.

## Testing

Fill the hotbar and enable with Delay 500: one stack drops every half second, empty slots skipped, then the module turns itself off. With `Drop Armour` and `Drop Offhand` on and armor worn: the armor and the offhand vanish in one tick at the end. `Hotbar Only` with armor on: the armor stays.
