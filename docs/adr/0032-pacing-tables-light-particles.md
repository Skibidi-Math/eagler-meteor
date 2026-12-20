# ADR 0032: Catch-up ticks paced, mesher tables kept, light maps updated in place, particles instanced

- Status: accepted
- Date: 2026-10-03

## Context

Still without a Chromebook, these changes were chosen as wins on any device, measured on
`laptop-floor`:

- **Catch-up ticks:** the slowest 1% of frames were mostly missed ticks run back to back after a stall.
- **Joining:** building the mesher's tables took ~7 s of the 22 s join, every time, for the same tables.
- **Fly-through GCs:** young collections averaged 10 ms (the lobby's 0.7 ms). Desktop JFR showed what
  lives long: 70 of 158 samples were the light engine copying its whole section map after each
  round of updates; 28 the occlusion graph cloning two sets.
- **Particles:** writing their vertices was 3.3% of the lobby.

## Decision

| Change | What | Off switch |
| --- | --- | --- |
| Catch-up ticks paced (`TickPacing`) | Owed ticks spread over frames: each frame runs the average needed (at least one), one more while over two frames' worth is owed. Debt capped at the game's own 10. Page only | `?ticks=game` |
| Mesher tables kept (`MeshTableCache`) | Encoded tables saved to `/incari/cache/mesher-tables.bin` in OPFS, keyed by build id, lighting settings, packs and every blocks-atlas sprite. Only with built-in packs and release builds | `?meshtables=build` |
| Mesher tables built ahead (`Meshing.prebuild`, 2026-12-03) | With no world yet (any screen, once the page's deferred models are in: before that the model manager throws) and no kept tables that fit, the tables are built in 4 ms slices on the background pool (on the page, after each frame) up to the states' flags and skip rules, which read block tags only a world binds (built without them, 2 of ~875 skip classes and every `blocks_fluid_flow` flag came out wrong). The world finishes, encodes and keeps them. `?mesher=verify` also builds them whole and compares the bytes. 26.4-pre-3, 4x CPU slowdown: the build had been 2.8 s of creating the first world after each new build; built ahead while the worker generates the world, creating it took 15.7 s instead of 16.3 s (8.0 s instead of 8.5 s unthrottled) | none |
| Mesher tables kept across worlds (`Meshing.sameInputs`, 2026-11-29) | A new world (a dimension, a server switch) makes a new section compiler over the same models; its tables and the workers' copy are kept, not read back or rebuilt. With a player's pack, which the cache above skips, each switch had stalled every section for the whole build (~2 s in the page, 6.7 s on `laptop-floor`). The loading screen also closes once the player's section is uploaded, not a third into its fade (~0.25 s) | none |
| Light maps updated in place (`LightCopies`) | Instead of copying ~8,700 sections' arrays after each round, update the visible map only at sections noted as changed. One-thread only. Light from remote servers is kept as it arrives, not copied | `?light=game`, `?light=verify` |
| Occlusion graph copies refilled | Two kept sets refilled instead of cloned for each full update | `?graph=game` |
| Particles instanced (`ParticleInstancing`, `ParticleInstanceRewrite`) | Each particle's 12 floats and 2 ints go to the GPU as one instance; the vertex shader builds the quad from `gl_VertexID`. Translucent order kept. Only when every pipeline a layer may use has an instanced copy | `?particlequads=game` |

A first tick-pacing version allowed 20 ticks of debt and drained faster as it grew: combat's 1% low
fell after its stalls. Capped at 10, it doesn't.

The benchmark now joins twice (`load.rejoinMillis`), as a player's every later join.

## Results

`laptop-floor`, release build, 2026-10-03:

- **Tables:** built in 6.7 s, read back in 0.23 s. Rejoin 13.0–13.8 s vs 18.8–19.6 s.
- **Tick pacing**, fly-through (6 runs each): 1% low 26.9 vs 18.3 fps; slowest-1% frame 20.9 vs
  36.1 ms. Combat and lobby unchanged.
- **Light and graph copies:** young GCs 40 vs 44 and 347–369 vs 376–417 ms total; p99 frame 26.3 vs
  28.5 ms. `?light=verify` over 1,000 swaps: no difference.
- **Particles:** lobby render submit 15.1 vs 15.9 ms; 33.1 vs 31.6 fps.
- Screenshot diffs 15/15 (particles 0.9989, drawn instanced). `TickPacingTest`,
  `ParticleInstanceRewriteTest`.

## Not done

- **Chunk data off the GC heap:** JFR named the light copies, not chunk storage.
- **Decoding chunk packets off the main thread:** 2.4% of the page; too little to pay for a worker's copies.
- **Lithium's shape and collision caches:** collisions were 1–2%.
- **Found for later:** every packet handed to the game's thread costs a throw, ~10x dearer off the
  main thread (`PacketHandoffProbe`). ADR 0033 takes it.

## Consequences

- More vendor patches (tick hook, light swap and accessors, graph copies, four particle hooks).
- The kept tables cost 11 MB of heap the first start of each build, while it writes them. From the next start
  they're an in-place file (ADR 0041, OPFS only): the page reads them for the one open and keeps only their size.
- The tables' key must name every input; a new one (a model-changing setting) must join it.
- After a stall the game runs up to 10 ticks behind the clock for a few frames.
- In-place light trusts every change notes its section, as in 26.3; `?light=verify` checks.
- Particle positions are the GPU's arithmetic; the screenshot diffs check them.
