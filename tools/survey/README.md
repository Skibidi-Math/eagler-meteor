# tools/survey: the TeaVM compile survey

Compiles the whole client with TeaVM and records everything between it and a browser build:
missing classes and members, JDK classes TeaVM lacks, natives and reflection. Each finding is
triaged as **stub**, **shim**, **rewrite** or **delete** into
[`docs/port-backlog.md`](../../docs/port-backlog.md). `tools/webbuild` uses the same rules.

```sh
./incari fetch                                              # once
JAVA_HOME=<JDK 25> ./incari survey                          # about a minute
JAVA_HOME=<JDK 25> ./incari survey --reclassify             # re-triage the last run, seconds
```

`INCARI_SURVEY_OPTS=-Xmx20g` raises the heap (default 12 GB).

## How it works

1. **Class path:** the client jar plus libraries `rules.txt` marks `keep`. Libraries marked
   `replace` or `delete` (LWJGL, JNA, OSHI…) stay off, so each call into them is a finding.
2. **Roots:** every method of every client class is an entry point (except `no-root` packages such
   as data generators, and `absent` ones), since following `main()` misses code behind callbacks.
3. **Host JDK hidden,** so JDK classes TeaVM lacks are reported, not silently compiled in.
4. **Stub rounds:** missing symbols get default-returning stubs, and it recompiles until nothing new
   turns up. Stubs are for analysis only; everything stubbed is still a finding.
5. **Scan and triage:** a bytecode scan adds reflection and missing-class references; each finding
   takes the first matching rule in `rules.txt`.

## Leaving client classes out (`absent`)

`no-root` only stops the survey starting from a class; anything that still references it links it.
`absent <class glob> <reason>` takes the classes off the class path entirely, in the survey and
in `tools/webbuild`, as a `delete` library is (`LeftOutHidingLoader`, `Origins.isLeftOut`):

- Every reference to them becomes a missing symbol, filed under **delete** with the line's reason,
  before any triage rule is tried. The web build strips it (`RemovalTransformer`): calls vanish,
  `new` and returned values are null or zero, `instanceof` is false, a missing supertype goes.
- Only for code the browser can't reach, or whose stripped calls do no harm. The reason says which.
- Not for classes a kept class extends, or that a registry bootstraps from: a null there crashes.
  Check `removed.txt` after the next web build.

| Left out | Why it's safe |
| --- | --- |
| `com.mojang.realmsclient.client.worldupload` | Only Realms' reset and upload screens use it; the browser never gets past Realms' availability check |
| `DebugEnvironmentAttributeOptionsScreen` | Its key needs `MC_DEBUG_ENABLED` or Mojang's IDE; stripped, it just closes the open screen |

Checked and left in (26.4): `screens.friends` and the new `screens.social` classes (the Social
Interactions screen extends and builds their classes), `util.monomorphizer` (worldgen's `Upscaler`
extends it), `gametest` and `server.jsonrpc` (built-in and data registries bootstrap from them).

## Files

| File | What |
| --- | --- |
| `rules.txt` | The policy: which libraries compile in, which packages aren't roots or are left out, a triage rule per work item |
| `Main`, `Roots`, `TeaVmSurvey`, `Stubs`, `BytecodeScanner`, `Backlog` | Orchestration, roots, compile rounds, scan, markdown |
| `docs/port-backlog.md` (tracked) | Counts and a table per work item: API and package names only, never game code |
| `work/survey/<version>/` (ignored) | Every call site, and the saved result `--reclassify` reuses |

## Invariants

- **Exactly JDK 25.** TeaVM can't read Java 26 classes, and "missing" depends on the JDK.
- **Deterministic:** sorted, no timestamps.
- **Every library has a rule,** and no committed backlog has unclassified findings.

## How to test

```sh
./gradlew :tools:survey:test     # rules, stubs and roots; the full survey runs by hand
```
