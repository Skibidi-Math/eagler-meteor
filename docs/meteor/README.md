# Meteor port docs

The port of Meteor Client's feature set onto Incari, as fresh code, targeting Minecraft 26.3 in
the browser (TeaVM -> WebAssembly, WebGL2).

| Document | What |
| --- | --- |
| [CONVENTIONS.md](CONVENTIONS.md) | How the port is written: base classes, facade, events, utilities, rules |
| [PATCHES.md](PATCHES.md) | The adapter hook backlog (P-xx) every waiting module lists |
| [HOOK-INVENTORY.md](HOOK-INVENTORY.md) | Where each Meteor mixin's job lands in the port |
| [PORT-STATUS.md](PORT-STATUS.md) | Per-module fidelity matrix and counts |

## Quick start

```sh
./incari setup                  # download 26.3, decompile, apply patches into work/client
npm ci
./incari assets
./gradlew :app-desktop:run      # desktop runtime: every port module is there, fast iteration
./gradlew :app-web:teavm        # browser build (~10 min)
./gradlew :app-web:serve        # http://localhost:8080/
```

The port's modules live in `features/<id>` (registered from `client/.../Features.java`), built on
the `meteor/` layer. Enable them in the module menu or with `.toggle <module>` once CommandHost
is on. Test on your own server: Paper 26.3 behind EaglerXServer, or Incari's vanilla bridge.

## Verifying changes

The port carries its own static checks (run from the repo root, no JDK tooling needed):

```sh
python3 scripts/api_lint.py       # every facade/util call in all 169 modules against real sources
python3 scripts/wiring_check.py   # Features.java imports vs files, Gradle wiring, package paths
python3 scripts/gen_port_status.py  # regenerates docs/meteor/PORT-STATUS.md from the module sources
```

PORT-STATUS.md is generated — edit module javadocs (the "Known gaps" paragraphs) rather than the
table, then rerun the generator. PATCHES.md is the hook backlog: each P-xx cites the Meteor mixins
it mirrors and the modules waiting on it.

## Rules (inherited from Incari, unchanged)

Never commit Mojang files or builds; never copy decompiled or Meteor code; patches are committed
in `work/client` and generated with `./incari rebuild`; run a module's checks before finishing it.
