# Infinity Miner

Mines forever by repairing the pickaxe with mending. Status: PARTIAL (marks targets; mining and pathing need P-41 and a pathfinder).

Mirrors Meteor's `InfinityMiner` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/InfinityMiner.java).

## What works

- Watches the held pickaxe's durability percent: above the mine threshold it scans the surroundings for the target ore (diamond/iron/emerald, both stone variants), below the repair threshold it marks the repair ore (coal) instead, always the nearest cell with a PRIORITY_HIGH rotation and a swing. A box marks the target.
- Log-out disconnects when the inventory is full.

## Gaps

- Meteor drives Baritone to path and mine. The continuous destroy packets need the mining-control hook (P-41), and walking home needs pathing the browser port doesn't have; with log-out on and the inventory full the module still saves you. The block lists become one target-ore and one repair-ore choice.

## Testing

Wear a mending pickaxe, stand in a diamond vein, enable the module: the nearest diamond ore is marked and aimed at. Set the repair threshold low and watch the target switch to coal as durability drops.
