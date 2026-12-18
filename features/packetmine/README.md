# Packet Mine

Mines blocks without the mining animation. Status: PARTIAL (acquires, aims and auto-switches; the destroy packets need mining control, P-41).

Mirrors Meteor's `PacketMine` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/PacketMine.java).

## What works

- Keeps a standing target: whatever block your crosshair rests on, acquired through `self().raycast`, held until the block is gone or you walk out of range. Each active tick it turns to the target with a PRIORITY_HIGH rotation and draws the box. With auto-switch on, a matching tool family (shovel/axe/pickaxe) is selected from the hotbar when a target is acquired.

## Gaps

- Meteor sends the start/stop destroy sequence itself (with optional abort spam to hide progress) and switches to the best tool when the block is ready; those need the mining-control hook (P-41, Meteor's `ClientPlayerInteractionManagerMixin` via `startPrediction`). Until it lands, break the marked block by hand.

## Testing

Aim at a stone block for a moment, look away: the box stays on it and your rotation returns to it each tick. Turn auto-switch on with a pickaxe in the hotbar: the pickaxe is selected when the target is acquired.
