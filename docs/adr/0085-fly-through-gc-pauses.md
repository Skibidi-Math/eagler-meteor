# ADR 0085: What the fly-through's GC pauses are

- Status: accepted
- Date: 2026-12-10
- Builds on: ADR 0025 (memory diet), ADR 0027 (GC trace), ADR 0084

## Context

The fly-through's longest GC pause is 14–60 ms on `desktop-cpu4` (budget 16), and has been over
budget in most runs since ADR 0043. This pass set out to find what the pauses are made of before
changing anything.

## Findings

From `-Pbenchmark.gcTrace` (four runs before the change below, three after), 55 s of fly-through:

| What | How often | Main-thread time each |
| --- | --- | --- |
| Scavenge (young generation) | ~45 a run, every ~1.6 s | 4–6 ms |
| Major GC started by an allocation limit | 2–3 a run | 5–12 ms finalizing, then **18–26 ms in the embedder's GC epilogue** |
| Major GC started by V8's memory reducer | 1–2 a run | 30–58 ms finalizing (compacts the heap), 13–32 ms in a safepoint epilogue, ~19 ms embedder epilogue: 70–95 ms in all |

- **The report's GC pause misses the epilogues.** It sums `MajorGC` events, which end before them;
  a "10 ms" major GC holds the thread ~31 ms. The epilogue is browser work with no trace events of
  its own (Blink's and Oilpan's categories show nothing inside it). It isn't the tracer's: with
  `-Pbenchmark.noTrace` the worst frames are no better (41–244 ms against 40–89).
- **The memory reducer runs because the page's GC is cheap.** V8 starts it when collections take
  under 0.7% of the time ("low allocation rate"); the scavenges take ~0.3%. A page can't change
  that heuristic.
- **Major GCs come from promotion.** The old generation grows 1.5–2 MB a second as chunks load
  and unload (~12 a second at render distance 8), and the live heap is ~320 MB. A heap snapshot
  by size: ~1,900 light arrays (`byte[2048]`), ~3,100 block-state arrays (`long[]`, 2–2.7 KB), and
  much else in small objects. No single kind dominates. Sky light that is all 15 (which vanilla's
  `DataLayer` could hold without an array) is ~1.5 arrays a chunk, too little to matter.
- **Every `LockSupport` park and unpark made weak references.** Incari's `LockSupport`
  (`web-classlib`) kept permits in a `WeakHashMap`, and each park and unpark removed and put an
  entry: a JavaScript `WeakRef` and two `FinalizationRegistry` registrations each time, many
  times a frame (the sound thread, Netty's loop, every task handed to them). Now each thread has
  one state object, kept in an identity map; finished threads go when a new thread first parks.
  The GC phases didn't change measurably (below): weak cells weren't what the pauses spend.

| Fly-through, per run (ms) | Before (3) | After (3) |
| --- | ---: | ---: |
| Scavenges, total | 122–132 | 109–140 |
| Major GCs (`MajorGC`), total | 56–84 | 48–81 |
| Embedder epilogues, total | 65–85 | 67–88 |

## Decision

- Keep the `LockSupport` change: it allocates nothing per park, and calls into JavaScript less.
- New benchmark options to look further: `-Pbenchmark.noTrace` (frames without a trace),
  `-Pbenchmark.heapProfile=allocations` (every allocation, garbage too; WebAssembly frames don't
  show, so it finds the runtime's own allocations: `currentTimeMillis` makes a `Date` each call,
  ~1% of the fly-through's), and `-Pbenchmark.gcTrace` now also writes the raw trace with Blink's
  and Oilpan's collector events and the main thread's tasks.

## Consequences

- The 16 ms budget stays, and stays missed: the pauses are mostly V8's and Blink's fixed costs
  per major GC, plus the memory reducer, not something one change in Incari removes.
- Next, in order of promise:
  1. Fewer major GCs, by promoting less: reuse unloaded chunks' arrays for loaded ones (block
     states, light). Needs care: light layers are shared by the light engine's two maps
     (ADR 0032) and read by mesher snapshots.
  2. Name the epilogue's work with a native profiler (`perf` on Chromium with symbols); none was
     available here.
  3. Count the epilogues in the report's GC pause (they need `disabled-by-default-v8.gc`), so the
     figure matches what players feel; baselines would move.
