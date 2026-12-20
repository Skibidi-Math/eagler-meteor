# ADR 0083: 26.4's start-up pass: shapes compared by their boxes, walls shared, the font read in blocks

- Status: accepted
- Date: 2026-12-10
- Builds on: ADR 0025 (memory diet: `BlockStateSharing`), ADR 0026 (start-up), ADR 0021 (benchmark)

## Context

The first benchmark of the 26.4 release build, with the page's CPU slowed 4x (`desktop-cpu4`, the
Chromebook stand-in), matched or beat 26.3 in play. Start-up was the clearest cost players see:
8 s to the title from a reload, 14.6 s to join. Its CPU profile (`-Pbenchmark.profile`):

| Cost | Share of a warm start |
| --- | ---: |
| Block states' caches: sturdy faces (`BlockStateSharing.isSupporting`) | 10.7% |
| Wall shapes, built by each of the ~25 walls | 4.7% |
| Reading the Unicode font's `.hex` files, byte by byte | ~4% |

`BlockStateSharing` works out sturdy faces once per support shape, keyed by the shape object. 26.4's
37,840 states have 7,000 support shape objects but only 347 different shapes, so most lookups
missed.

The benchmark's `options.txt` was also still at 26.3's data version, so each of its starts built
the whole data fixer to upgrade it: a player's saved options do that once.

## Decision

| Change | What |
| --- | --- |
| Sturdy faces by boxes | An identity miss looks the shape up by its boxes (`toAabbs`): equal regions give equal answers. `BlockStateSharingTest` checks every state's 18 answers against the game's |
| Wall shapes shared | `WallShapes`: a shape per post height, wall top, post and sides, made once for every kind of wall (patch `blocks/0217`). `WallShapesTest` |
| Font read in blocks | `UnihexReader`: 64 KB reads, lines decoded where they lie with a digit table (patch `fonts/0218`). `UnihexReaderTest` reads the whole font with both readers and compares every glyph |
| Benchmark options | `options.txt` (and the screenshot scenes') at 26.4's version 5136, with the one change 26.4's fixers make to options |
| Join profile | `-Pbenchmark.profile` also profiles a join from a reload (`rejoin.cpuprofile`) |

On another branch (`perf/render`), `FrontendRenderPass.setPipeline` hands the pass's uniforms to
the new pipeline without putting each back in its map (`PassUniforms`): 1–2% of the lobby's CPU
in its profile, too little to show in the lobby's frame times.

## Results

`desktop-cpu4`, release build with names, Chrome 151, the same options file before and after:

| | Before | After (two runs) |
| --- | ---: | ---: |
| Warm start to the title | 7.96 s | 6.27 / 6.40 s |
| Warm start's first frame | 4.79 s | 3.49 / 3.61 s |
| Cold start to the title | 11.41 s | 9.89 / 9.79 s |
| Joining the server | 14.57 s | 12.92 / 13.16 s |
| Joining again, from a reload | 14.03 s | 12.09 / 12.18 s |
| Title screen heap, live | 287 MB | 278 / 277 MB |

The options file alone took the title heap from 308 to 287 MB in the benchmark. Play figures
didn't move outside run-to-run noise. Bootstrap also runs in the singleplayer server's worker, so
opening a world gains the same.

## Consequences

- Two more vendor patches (budget raised to 218 patches).
- Looked at and left: the lobby's world text (13% of its CPU, already a quad per call), particle
  light (its cache is cleared by every chunk load, as designed), and translucent index copies (4–5%
  of a fly-through's busy time; needs the sort to write rebased indices itself).
- The slowest 1% of frames often take two display intervals for 15–19 ms of work: the frame runs
  inside the animation frame callback, ticks included. Moving ticks out of it is a follow-up.
