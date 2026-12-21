# Packet Mine

Mines blocks by sending the destroy packets themselves, no mining animation. Status: PARTIAL (the full flow works: turn, delay, destroy pair, abort spam, auto-switch, render; the game's own swing can't be cancelled yet, P-41).

Mirrors Meteor's `PacketMine` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/PacketMine.java).

## What works

- Every left-click adds the block you're looking at as a target with its face; the oldest mines first, no duplicates.
- The turn comes first: a PRIORITY_HIGH rotation rides the next movement packet, and the START/STOP destroy pair goes out through the game's prediction sequence after the delay (Meteor's `ServerboundPlayerActionPacket` via `startPrediction`).
- Obscure breaking progress spams the abort packet every tick so the server shows no animation.
- Auto switch tells the server the fastest hotbar tool for the block is selected (the packet only; the client's own selection stays), then resyncs once the block is ready. Fastest means the highest tool tier of the block's family, Meteor's `findFastestTool`.
- Progress is Meteor's break delta: the tool's tier speed over hardness × 30 when the block drops, × 100 when it doesn't. Tier speeds by id (wood 2, stone 4, iron 6, diamond 8, netherite 9, gold 12); the harvest check approximates the correct-tool tags with a small tier table.
- Render with Meteor's settings: on/off, shape mode (both/sides/lines), and the four colors with his defaults (ready green side alpha 10, working red).

## Gaps

- The port can't cancel the game's own mining the way Meteor's `StartBreakingBlockEvent` does: the game may swing at the block while the packets work (P-41).
- The item's real attribute components (efficiency, haste, tool speed data) are P-31; tier speed by id stands in for them.

## Testing

In a single-player world, click a stone block: it turns red, the destroy packets go out (server-side it breaks without your swing), the box goes green when the math says ready and the block disappears. With auto switch on and a netherite pickaxe somewhere in the hotbar, the server sees it selected at the ready moment. Watch the break land faster with a better tool: progress counts the tool's tier speed.
