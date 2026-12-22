# TPS Counter

Estimates the server's TPS on your HUD. Status: FULL.

Mirrors DupersUnited's TPSCounter (wtf.dupers.dupersunited.modules.glitcha.TpsCounterModule).

## What works

- The server's time-update packet arrives once per twenty ticks it actually ran, so the gap between two arrivals says how long those ticks took: each arrival moves the estimate a fifth toward what the gap implies, clamped at 20, the mod's own smoothing (`tps = tps * 0.8 + min(20, instant) * 0.2`). The reading shows as `Server TPS: 19.8`.
- The color follows the mod's thresholds: green at 17 up, yellow from 12 to 17, red under 12 - the HUD element's tone, so the client's theme draws it.
- Past ten seconds without a time packet the element reads `Server TPS: FROZEN (Xs)`, the seconds in white, red and bold in the mod - the port shows it in the negative tone. The first packet back clears it; joining a world resets the estimate.
- The element sits at the top by default like the mod's (4, 93), draggable in the HUD editor, and it hides itself out of a world.

## Gaps

- The mod reads the packet's own day-time delta; the port times the packet arrivals. A server that batches time updates reads a hair differently, but the smoothing lands the two within a tenth on any healthy server.

## Testing

On a server: `Server TPS: 20.0` in green. On a lagging one: the number sags toward the truth and turns yellow, then red. Unplug the server's tick loop (or a badly lagging one): after ten quiet seconds the line reads `Server TPS: FROZEN (10.0s)` and the seconds grow.
