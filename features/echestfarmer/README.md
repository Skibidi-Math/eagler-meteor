# Ender Chest Farmer

Places and breaks ender chests to farm obsidian. Status: PARTIAL (placing works, the breaking half needs mining control, P-41).

Mirrors Meteor's `EChestFarmer` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/EChestFarmer.java).

## What works

- Scans the range for an air cell with solid ground, selects the ender chest slot, turns with a PRIORITY_HIGH rotation, and places through `self().useBlock` on the support's up face; a box marks the target on the world canvas.
- With self-toggle on, the module turns off once the obsidian amount is reached (counting either all obsidian in the inventory or only what was mined since start).

## Gaps

- The obsidian comes from breaking the chest back with a silk-touch pickaxe; the start/stop destroy sequence needs the mining-control hook (P-41). Until it lands, break the placed chests by hand and the cycle continues. Per-block entity and tool checks are behind the same hook.

## Testing

Stand on dirt with ender chests and a silk pickaxe, enable the module: a chest is placed and marked each interval. Break it by hand; the module places the next. With self-toggle and amount 8 it stops after eight obsidian.
