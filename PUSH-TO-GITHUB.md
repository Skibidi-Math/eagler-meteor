# Getting the port into your fork and onto CI

You forked Incari; the port lives in this tree. Three steps, no tokens pasted anywhere.

## 1. Install the runtime hooks (once, where the decompile lives)

The client was built and ran, but the modules had nothing driving them: the port's event
channels (chat, packets, movement, knockback, block break) had no vendor hooks firing them, and
the facade was never bound. Both are fixed in this tree — but the seven vendor hooks need the
decompiled Minecraft tree (`work/client/`), which only exists where `./incari setup` ran:

```sh
python3 scripts/meteor_hooks.py   # edits work/client, commits
./incari rebuild                  # bakes the commit into patches/
```

The script reports each hook: [OK] installed, [SKIP] already there, [FAIL] anchor not found.
If anything FAILs, paste the output into the chat — the anchor adapts to your decompile's exact
shapes. `./incari rebuild` refuses to run if a hook half-applied; nothing is committed in that
case.

Then the smoke test that replaces "does nothing":

```sh
./gradlew :app-web:teavm -Pteavm.release
./incari build --only compatible --out /tmp/incari-web   # or serve as before
```

In game: type `.help` — the port's command host answers. Toggle Flight and move — the movement
event drives it. These prove the channels fire.

## 2. Push the port to your fork

```sh
git clone https://github.com/<you>/incari.git meteor-port-repo   # git prompts you; that's the auth
cd meteor-port-repo
rsync -a --exclude .git --exclude work --exclude .gradle \
    ~/Downloads/meteor-web-port-fork-v6/incari-client/ .
git add -A
git commit -m "Meteor port: 169 modules, port layer, runtime hooks, CI wiring"
git push origin main
```

(`git push` asks for a browser login or a token ON YOUR MACHINE — never in a chat.)

## 3. CI builds it

Your fork already runs Incari's CI on every push (it came with the fork): `./incari setup`,
then the full `./gradlew check` — which now compiles all 169 port modules, runs the repo guards
(module boundaries, Rust-status rows, version literals, no Mojang content) and the port's
format checks. Green means every module compiles on a clean machine; red comes with the exact
file and line, which is precisely the feedback loop the next fixes want.

Watch it: your repo on github.com → Actions. First run takes ~40-60 minutes (decompile is
one-time; later runs reuse the setup stamp only when the cache warms — expect similar on reruns).

## What CI can't do

CI never publishes a build — every build contains decompiled Minecraft code, which Mojang
doesn't allow redistributing, so there is no build-to-Pages workflow, by the project's rules and
by the law it restates. Play from your own machine (`./incari build`), or serve privately
(login-protected, docs/self-hosting.md). A public Pages URL for the game is the one thing this
fork shouldn't do, however the workflows are arranged.
