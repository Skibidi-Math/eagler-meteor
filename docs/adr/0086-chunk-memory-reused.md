# ADR 0086: Chunks' memory used again

- Status: accepted
- Date: 2026-12-11
- Builds on: ADR 0025 (memory diet), ADR 0030 (one thread), ADR 0032 (light maps in place), ADR 0085

## Context

ADR 0085 found that the fly-through's major GCs come from promotion: the old generation grows
~1.6 MB a second as chunks load and unload (~12 a second at render distance 8). A loaded world adds
~30 MB to the page's heap, and most of it lives exactly as long as its chunk: long enough to be
promoted, then garbage in the old generation. By kind (heap snapshot, title screen against the
fly-through):

| What | Live at render distance 8 |
| --- | ---: |
| Block-state arrays (`long[]`) | ~9.6 MB |
| Light arrays (`byte[2048]`) | ~7.9 MB |
| Threading detectors: each block and biome container's semaphore and lock, 9 objects in the page's class library, never used on one thread (ADR 0030) | ~140,000 objects, ~5 MB |

## Decision

Where the game's threads all run on one thread (the page), each with a page option to compare:

| Change | How | Option |
| --- | --- | --- |
| Sections used again (`ChunkReuse`) | A new chunk gets the sections of a chunk unloaded at least two frames before. A section reads a packet into the arrays it has wherever the bits per block match (the game's own `PalettedContainer.read`, as for a chunk sent again). The unloaded chunk's sections become one shared all-air section, so a stale reference reads air, never another chunk's blocks. | `?sections=game` |
| Light arrays used again (`LightArrays`) | Light packets decode into kept arrays, and the light engine's copies are made in them. An array goes back when its layer leaves both light maps (ADR 0032's in-place update is the moment) and no queued data keeps it. It's used again only from a later frame, and not while a mesher snapshot that began by then is still reading (a fill pauses between frames). Only the client's light: the integrated server saves and sends its own. | `?lightarrays=game` |
| One threading detector (`PaletteDetectors`) | Every block and biome container shares one detector; its checks were already skipped on one thread. | `?detectors=game` |
| The clock without a `Date` | TeaVM's `currentTimeMillis` import is `Date.now()` (`wakeups.ts`), page and worker. | none |

The desktop is unchanged: there another thread may be reading a chunk or a light layer.

## Results

`desktop-cpu4`, one release build, fly-through with `-Pbenchmark.gcTrace`, three runs each way,
alternating (`?sections=game&lightarrays=game&detectors=game` against the default):

| Per run | Off | On |
| --- | ---: | ---: |
| **Old generation's growth (MB/s)** | **1.54–1.60** | **0.90–0.96** |
| Old generation, least live (MB) | 243–244 | 237 |
| JavaScript heap live after a collection (MB) | 318–320 | 310–313 |
| Major GCs (main thread) | 4–5 | 2–5 |
| Memory reducer's GCs | 2 each run | 0–2 |
| Longest GC pause (ms) | 30–61 | 11–63 |
| 1% low (fps) | 25.6–27.7 | 26.8–29.5 |

- **Promotion is down ~40%**, every run. Whether a 55-second run holds one major GC fewer depends on
  where V8's limits fall, so the counts, the longest pause and the 1% low move within their noise;
  over a longer session there are fewer major GCs and memory-reducer GCs for the same distance.
- The heap snapshot after the fly-through holds ~290,000 fewer nodes (9.21 M to 8.92 M); the
  detectors and their locks are gone.
- The same frames: screenshots after the flight (looking ahead, back and down) differ between two
  runs with the changes off as much as between off and on, only where translucent ice is sorted.
- `ChunkReuseTest`: a used section reads a packet into the same blocks and biomes as a new one, for
  every pair of palette kinds. `LightArraysTest`: arrays go back only from a later frame and not
  under a reader that began by the frame they were given back.

## Consequences

- The fly-through's 16 ms GC budget is still missed in most runs: the epilogues and the memory
  reducer (ADR 0085) cost what they cost per collection.
- What still promotes (~0.9 MB/s) has no single kind left behind it; next would be counting
  allocations by site in the page, which Chrome can't show for WebAssembly frames (ADR 0085).
- The game's lifetimes are now load-bearing: a new reader of a chunk's sections or light layers
  that keeps them across frames must say so (`LightArrays.readStarted`), or read copies.
