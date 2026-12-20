# ADR 0084: 26.4's play pass: packets paced, chunk changes batched, text replayed

- Status: accepted
- Date: 2026-12-10
- Builds on: ADR 0021 (benchmark), ADR 0031 (floor profiles), ADR 0032 (tick pacing), ADR 0083

## Context

After 26.4's start-up pass (ADR 0083), the release build's profiles on the CPU-throttled desktop
(`desktop-cpu4`, the Chromebook stand-in) were read frame by frame, not only in total. At 60 fps a
frame that runs even a little past the display's interval stays on screen for two of them, so the
1% low of the fly-through and the arena sat near 25 fps although their frames averaged 5 ms of work.
The slowest 1% of frames were:

| Scene | What filled them |
| --- | --- |
| Fly-through | Chunk packets handled in bursts: a batch's loads and unloads in one frame, 10–15 ms. Most of a load or unload was Incari's own `TintBlend.chunkChanged`, a pass over its 8,192-slot biome table for each chunk |
| Arena, lobby | Ticks, a quarter to a half of them `ClientLevel.animateTick`: 1,334 random positions a tick, each with its block, again its fluid, and its biome |

The lobby (80 players with name tags, 176 signs, holograms) ran at 28 fps. A sixth of its CPU was
world text: every glyph of every sign line and name tag walked, posed and written each frame.

## Decision

| Change | What | Exact? |
| --- | --- | --- |
| Packets paced (`PacketPacing`, patch `ticks/0220`) | A frame handles packets for 4 ms, then leaves the rest, in order, for the next; 2 ms more for each frame in a row that left some (16 at most). Not while the world loads (no level, or its loading screen), so joining is as fast. The server's chunk rate is unchanged: the client measures it on the network thread | Same packets, same order; some a frame later |
| Chunk changes batched (`TintBlend`) | A chunk load or unload is noted; the biome table is cleaned for all of them in one pass at the next lookup | Yes |
| Ambient ticks' fluid from the block (patch `particles/0221`) | `state.getFluidState()`, which is what `getFluidState(pos)` reads, without the second chunk lookup | Yes |
| Ambient particles without biomes (`AmbientParticles`) | While no chunk sent in this world has a biome with ambient particles in its palette (all of the overworld and the end), the tick's value is the same everywhere: worked out once, no biome looked up | Yes |
| Block entities outside the view (`BlockEntityCulling`, patch `render/0222`) | Each block entity in a visible section is tested against the frustum, with a block of margin (two more above) for those that draw outside their block | Nothing visible is left out |
| Text replayed (`TextReplay`) | A kept layout (`TextLayouts`) records its vertices once per way of drawing, in its own space, and writes them again each frame placed by the pose (JOML's fused multiply-adds, in order) and lit by the light. Only font sheet glyphs and effects; player heads and sprites in text go the game's way. `TextReplayTest` compares every vertex with the game's | Yes, to the bit |
| Sign line widths kept (`SignLines`, patch `text/0223`) | By the line object, which a sign keeps until its text changes; cleared with the fonts | Yes |

Each has a page option that turns it off, to compare: `?packets=game`, `?beculling=off`,
`?textreplay=game`, and the existing `?ambient=game`, `?tint=game`, `?signs=game`.

## Results

`desktop-cpu4` (RX 9060 XT, CPU throttled 4x), release build with names, Chrome 151.
Ranges over runs. "Off" is this build with `?packets=game&beculling=off&textreplay=game&signs=game`,
run alternately with "on", so it holds the changes that have no switch (the biome table, ambient
particles).

| Figure | Before (`0eb0b12`, 3 runs) | Off (3) | On (4) |
| --- | ---: | ---: | ---: |
| Lobby, median fps | 27.8 | 28.3–29.2 | **32.3–34.6** |
| Lobby, render submit (ms) | 18.4 | 18.9–19.3 | **15.7–16.1** |
| Lobby, tick (ms) | 6.8 | 5.0–5.4 | 4.3–4.7 |
| Lobby, 1% low fps | ~15 | 14.9–16.8 | 16.3–18.0 |
| Arena, 1% low fps | 22–25 | 32.1–36.3 | 26.2–37.6 |
| Fly-through, 1% low fps | 21–27.5 | 27.0–28.5 | 24.7–30.0 |
| Fly-through, 99th percentile (ms) | 28 | 26.6–29.4 | 23.6–32.1 |
| Fly-through, longest GC pause (ms) | ~62 | 27–59 | 32–60 |
| Joining the server (s) | 13.2 | 12.9–13.0 | 12.6–13.1 |

- The lobby is 13% faster, all of it from text: 3 ms less submit work a frame.
- The arena's 1% low rose by about a third with the changes that have no switch.
- Packet pacing and block entity culling show nothing above this benchmark's noise in the
  fly-through, whose chunk bursts are few. They are kept: neither costs anything measurable, and a
  slower server or link than the local one sends bigger bursts.
- The fly-through's GC pauses (up to 60 ms, budget 16) are untouched: the next thing to look at.

## Consequences

- Four more vendor patches (budget raised to 223 patches, 1,326 context lines).
- Packets that come in a burst can reach the game a frame or two later than before; a frame that
  handled them all at once would have been that much later on screen anyway.
- Not done: the lobby's draw calls (each see-through name tag is two, a background and its text, in
  distance order), entity models' bone matrices, and the translucent index copies (ADR 0083).
- The Rust build has none of these: they are changes to the Java game's own code paths.
