#!/usr/bin/env python3
"""Installs the Meteor port's event-channel hooks into the decompiled Minecraft tree
(work/client) and commits them, so `./incari rebuild` bakes them into patches/.

Run ON A MACHINE THAT HAS RUN ./incari setup (needs work/client):

    python3 scripts/meteor_hooks.py

Every hook is wrapped in `// Meteor start:` / `// Meteor end:` like Incari's own
(// Incari start:) hooks, calls incari.client.modules.MeteorGameViews (the adapter
that fires the framework's channels), and is idempotent: an already-installed hook is
skipped. A hook whose anchor doesn't match is reported; the run exits non-zero when
anything failed, so CI can't bake a half-hooked tree silently. After this, run:

    ./incari rebuild          # regenerates patches/ from the work/client commit
"""
import os
import re
import subprocess
import sys

# The repo this script lives in; work/client comes from ./incari setup in it.
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TREE = os.path.join(ROOT, "work/client/src/main/java")
NET = "incari.client.modules.MeteorGameViews"


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def write(path, text):
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)


def install(name, rel, pattern, lines, capture_group=None, template=None):
    """Returns 'installed' | 'already' | 'failed', with a reason for failed."""
    path = os.path.join(TREE, rel)
    if not os.path.exists(path):
        print(f"  [FAIL] {name}: {rel} not found")
        return "failed"
    text = read(path)
    if "// Meteor start:" in text and name in text:
        print(f"  [SKIP] {name}: already installed")
        return "already"
    matches = list(re.finditer(pattern, text, re.M))
    if not matches:
        print(f"  [FAIL] {name}: anchor not found in {rel}: {pattern}")
        return "failed"
    match = matches[0]
    if template:
        names = match.groups()
        block = template.format(*names)
    else:
        block = lines
    # Insert right after the method body's opening brace: the first '{' from the
    # signature onwards (Vineflower puts it on the signature line).
    insert_at = text.index("{", match.start()) + 1
    new_text = text[:insert_at] + "\n" + block + text[insert_at:]
    write(path, new_text)
    print(f"  [OK]   {name}: installed in {rel}")
    return "installed"


# The patches already carry the hooks main has baked (setup applies them), possibly in an
# earlier form. Strip every Meteor block in the hooked files first, so the install below is
# the only hook form in the tree and the rebuild regenerates one clean meteor patch.
print("Clearing any earlier hook forms:")
for rel in (
    "net/minecraft/client/multiplayer/ClientPacketListener.java",
    "net/minecraft/client/multiplayer/chat/ChatListener.java",
    "net/minecraft/client/KeyboardHandler.java",
    "net/minecraft/network/Connection.java",
    "net/minecraft/world/entity/LivingEntity.java",
    "net/minecraft/client/multiplayer/MultiPlayerGameMode.java",
):
    path = os.path.join(TREE, rel)
    if not os.path.exists(path):
        continue
    text = read(path)
    cleared = re.sub(r"[ \t]*// Meteor start:.*?// Meteor end\n?", "", text, flags=re.S)
    if cleared != text:
        write(path, cleared)
        print("  [OK]   cleared old blocks in", rel)

print("Installing Meteor port hooks:")

results = {}

# CHAT_SEND: the message the player sends, before the packet is made. 26.4.1's parameters are
# final, so the hook never reassigns: when the gate is armed the adapter takes the message
# over entirely (commands, listeners, then the resend under a passthrough flag); otherwise the
# game's own path runs untouched.
results["chat-send"] = install(
    "chat-send",
    "net/minecraft/client/multiplayer/ClientPacketListener.java",
    r"public void sendChat\(\s*(?:final )?String (\w+)\)",
    None,
    template=(
        "        // Meteor start: modules see and change outgoing chat (the . commands).\n"
        "        if (incari.client.modules.MeteorGameViews.chatGate()) {{\n"
        "            incari.client.modules.MeteorGameViews.chatSend({0});\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# COMMAND_SEND: the command the player sends with the slash prefix (the /du commands the
# dupers tutorials type run client-side, never as a server packet). Same shape as chat-send:
# when the gate is armed the adapter takes the command over entirely and resends what isn't
# the mod's.
results["command-send"] = install(
    "command-send",
    "net/minecraft/client/multiplayer/ClientPacketListener.java",
    r"public void sendCommand\(\s*(?:final )?String (\w+)\)",
    None,
    template=(
        "        // Meteor start: the mod's /du commands run client-side (the dupers gate).\n"
        "        if (incari.client.modules.MeteorGameViews.commandGate()) {{\n"
        "            incari.client.modules.MeteorGameViews.commandSend({0});\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# SCREEN_KEY: the keyboard handler's own key events. The game's key mappings count nothing
# while a screen is open, but the mod's keybinds fire while a container screen is (its
# KeybindManager polls the raw keys during exactly those screens, skipping text boxes) - the
# chest-open F7 blink is the mod's core workflow. The adapter decides; the presses land in
# GameKeys and the binding loop drains them on its next tick.
# 26.4.1's decompiled signature keeps `final` only where an annotation rides along (Vineflower
# strips the bare ones), so the strict anchor below makes every modifier and annotation
# optional. When even that misses, the installer parses the actual `public void keyPress`
# declaration out of the file and builds the call from what it found - a two-arg form (the
# KeyEvent carrying the action) reads the action through the accessor the handler's own body
# uses - instead of failing blind.
results["screen-key"] = "failed"
_kb_path = os.path.join(TREE, "net/minecraft/client/KeyboardHandler.java")
_kb_strict = (
    r"public void keyPress\(\s*(?:final\s+)?long (\w+),\s*"
    r"(?:@\w+(?:\([^)]*\))?\s+)?(?:final\s+)?int (\w+),\s*"
    r"(?:final\s+)?KeyEvent (\w+)\)"
)
if not os.path.exists(_kb_path):
    print("  [FAIL] screen-key: net/minecraft/client/KeyboardHandler.java not found")
else:
    _kb_text = read(_kb_path)
    if "MeteorGameViews.containerScreenKey" in _kb_text:
        print("  [SKIP] screen-key: already installed")
        results["screen-key"] = "already"
    else:
        _kb_match = None
        _kb_call = None
        _m = re.search(_kb_strict, _kb_text, re.M)
        if _m:
            _window, _action, _event = _m.groups()
            _kb_call = (
                "incari.client.modules.MeteorGameViews.containerScreenKey"
                f"({_window}, {_action}, {_event});")
            print(f"  [OK]   screen-key: strict anchor matched "
                  f"(window={_window}, action={_action}, event={_event})")
            _kb_match = _m
        else:
            _d = re.search(r"public void keyPress\(([^)]*)\)", _kb_text, re.S)
            if not _d:
                print("  [FAIL] screen-key: no `public void keyPress(` in KeyboardHandler.java")
            else:
                _decl = re.sub(r"\s+", " ", _d.group(1)).strip()
                print("  [..]   screen-key: strict anchor missed; the actual declaration is:")
                print(f"         public void keyPress({_decl})")
                _params, _depth, _cur = [], 0, ""
                for _ch in _decl:
                    if _ch in "<([":
                        _depth += 1
                    elif _ch in ">)]":
                        _depth -= 1
                    if _ch == "," and _depth == 0:
                        _params.append(_cur.strip())
                        _cur = ""
                    else:
                        _cur += _ch
                if _cur.strip():
                    _params.append(_cur.strip())
                _parsed = []
                for _p in _params:
                    _toks = _p.split()
                    if len(_toks) >= 2:
                        _parsed.append((_toks[-2], _toks[-1]))
                _window = _action = _event = None
                for _typ, _nam in _parsed:
                    if _typ == "long" and _window is None:
                        _window = _nam
                    elif _typ == "int" and _action is None:
                        _action = _nam
                    elif _typ == "KeyEvent" and _event is None:
                        _event = _nam
                # The names came out of free-form decompiled text, and they are interpolated
                # verbatim into the generated Java call (and into a regex below). Only a plain
                # Java identifier may pass; anything else fails the install loudly instead of
                # smuggling code into the baked patch.
                if any(
                        _n is not None
                        and not re.fullmatch(r"[A-Za-z_$][A-Za-z0-9_$]*", _n)
                        for _n in (_window, _action, _event)):
                    print(f"  [FAIL] screen-key: a parsed parameter name is not a plain Java "
                          f"identifier (long={_window}, int={_action}, KeyEvent={_event}); "
                          f"refusing to interpolate it into the generated hook call")
                    _window = _action = _event = None
                if _window and _action and _event:
                    _kb_call = (
                        "incari.client.modules.MeteorGameViews.containerScreenKey"
                        f"({_window}, {_action}, {_event});")
                    print(f"  [..]   screen-key: adapted to "
                          f"(window={_window}, action={_action}, event={_event})")
                    _kb_match = _d
                elif _window and _event and not _action:
                    _acc = re.search(
                        rf"{_event}\.(\w*ction)\(\)",
                        _kb_text[_d.end():_d.end() + 6000])
                    if _acc:
                        _kb_call = (
                            "incari.client.modules.MeteorGameViews.containerScreenKey"
                            f"({_window}, {_event}.{_acc.group(1)}(), {_event});")
                        print(f"  [..]   screen-key: adapted to (window={_window}, event={_event}, "
                              f"action read through {_event}.{_acc.group(1)}())")
                        _kb_match = _d
                    else:
                        print(f"  [FAIL] screen-key: two-arg keyPress but the body never reads "
                              f"an action off {_event} (no {_event}.somethingAction())")
                else:
                    print(f"  [FAIL] screen-key: couldn't classify the parameters "
                          f"(long={_window}, int={_action}, KeyEvent={_event})")
        if _kb_match is not None:
            _insert_at = _kb_text.index("{", _kb_match.end()) + 1
            _block = (
                "        // Meteor start: module toggle keys also fire while a container screen is open (the mod's keybinds).\n"
                f"        {_kb_call}\n"
                "        // Meteor end")
            _kb_text = _kb_text[:_insert_at] + "\n" + _block + _kb_text[_insert_at:]
            write(_kb_path, _kb_text)
            print("  [OK]   screen-key: installed in net/minecraft/client/KeyboardHandler.java")
            results["screen-key"] = "installed"

# CHAT_RECEIVE: system messages (join/leave, server chat) as the client shows them.
results["chat-receive"] = install(
    "chat-receive",
    "net/minecraft/client/multiplayer/chat/ChatListener.java",
    r"public void handleSystemMessage\(\s*(?:final )?Component (\w+),\s*(?:final )?boolean (\w+)\)",
    None,
    template=(
        "        // Meteor start: modules see incoming chat.\n"
        "        if (incari.client.modules.MeteorGameViews.chatReceive({0}.getString())) {{\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# PACKET_SEND: the connection's two-arg send, the funnel Meteor's mixin targets (the one-arg
# delegate and every queue flush land in it; the three-arg overload stays unhooked, so a
# packet fires once). 26.4.1 spells it with final parameters and @Nullable.
results["packet-send"] = install(
    "packet-send",
    "net/minecraft/network/Connection.java",
    r"public void send\(\s*(?:final )?Packet<\?> (\w+),\s*(?:final )?@Nullable ChannelFutureListener (\w+)\)",
    None,
    template=(
        "        // Meteor start: modules see outgoing packets.\n"
        "        if (incari.client.modules.MeteorGameViews.packetSend({0})) {{\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# PACKET_RECEIVE: before Incari's own ADR 0033 handoff, so a cancelled packet skips both
# paths (the game-thread queue and the direct dispatch), and a pass-through lets the handoff
# decide. The hook must not sit between the handoff's unbraced `if` and its statement: the
# hook would become the if's body, and a queued packet would be dispatched immediately AND
# again from the queue (the duplicate chat_type registry entry that killed the join). patches/
# budget.properties is at 234 now (PRs #91 and #92), so every regeneration, the receive hook
# fix and the exception-catch hook alike, lands.
path = os.path.join(TREE, "net/minecraft/network/Connection.java")
if os.path.exists(path):
    text = read(path)
    anchor = (
        "            if (packetListener.shouldHandleMessage(packet)) {\n"
        "                try {\n"
        "                    // Incari start: a packet its handler only hands to the game's thread is queued without the round trip (ADR 0033)\n"
    )
    block = (
        "            if (packetListener.shouldHandleMessage(packet)) {\n"
        "                try {\n"
        "                    // Meteor start: modules see incoming packets; the cancel covers the\n"
        "                    // queued handoff below and the direct dispatch alike.\n"
        "                    if (incari.client.modules.MeteorGameViews.packetReceive(packet)) {\n"
        "                        return;\n"
        "                    }\n"
        "                    // Meteor end\n"
        "                    // Incari start: a packet its handler only hands to the game's thread is queued without the round trip (ADR 0033)\n"
    )
    if anchor in text:
        text = text.replace(anchor, block, 1)
        write(path, text)
        print("  [OK]   packet-receive: installed in net/minecraft/network/Connection.java")
        results["packet-receive"] = "installed"
    else:
        print("  [FAIL] packet-receive: the handoff anchor not found")
        results["packet-receive"] = "failed"
else:
    results["packet-receive"] = "failed"

# EXCEPTION_CATCH: the head of the connection's exceptionCaught, Anti Packet Kick's hook.
# Swallowing here keeps the connection alive where the game's own handler would disconnect;
# the adapter decides, and passes timeouts and the encoder's skip exception through.
results["exception-catch"] = install(
    "exception-catch",
    "net/minecraft/network/Connection.java",
    r"void exceptionCaught\(\s*(?:final )?ChannelHandlerContext \w+,\s*(?:final )?Throwable (\w+)\)",
    None,
    template=(
        "        // Meteor start: Anti Packet Kick swallows the connection's exceptions.\n"
        "        if (incari.client.modules.MeteorGameViews.exceptionCaught({0})) {{\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# MOVE: the physics step's start, where Meteor's PlayerMoveEvent fires. All entities
# travel; the adapter filters to the local player.
results["move"] = install(
    "move",
    "net/minecraft/world/entity/LivingEntity.java",
    r"public void travel\(\s*(?:final )?Vec3 (\w+)\)",
    None,
    template=(
        "        // Meteor start: modules drive the local player's step.\n"
        "        if (incari.client.modules.MeteorGameViews.move(this)) {{\n"
        "            return;\n"
        "        }}\n"
        "        // Meteor end"),
)

# KNOCKBACK: the motion packet applied to entities; the adapter filters to the player. The
# hook sits AFTER the handler's thread handoff, not at the brace: the channel must fire on the
# game thread, and PacketHandoffTest reads the patched tree expecting the handoff first.
path = os.path.join(TREE, "net/minecraft/client/multiplayer/ClientPacketListener.java")
if os.path.exists(path):
    text = read(path)
    if "MeteorGameViews.knockbackMotion" in text:
        print("  [SKIP] knockback: already installed")
        results["knockback"] = "already"
    else:
        method = re.search(
            r"public void handleSetEntityMotion\(\s*(?:final )?ClientboundSetEntityMotionPacket (\w+)\) \{\n",
            text)
        if not method:
            print("  [FAIL] knockback: handleSetEntityMotion anchor not found")
            results["knockback"] = "failed"
        else:
            packet = method.group(1)
            handoff = re.compile(
                r"(PacketUtils\.ensureRunningOnSameThread\("
                + packet
                + r", this, this\.minecraft\.packetProcessor\(\)\);\n)")
            placed = handoff.search(text, method.end())
            if not placed:
                print("  [FAIL] knockback: the handler's thread handoff not found")
                results["knockback"] = "failed"
            else:
                block = (
                    "        // Meteor start: modules can cancel knockback.\n"
                    "        if (incari.client.modules.MeteorGameViews.knockbackMotion(" + packet + ")) {\n"
                    "            return;\n"
                    "        }\n"
                    "        // Meteor end\n")
                text = text[: placed.end()] + block + text[placed.end() :]
                write(path, text)
                print("  [OK]   knockback: installed after the handler's thread handoff")
                results["knockback"] = "installed"
else:
    results["knockback"] = "failed"

# SUGGESTIONS: the server's answer to a command-completion request, as it's applied
# (the TabScan, the pay-all queue, the plugin scanner). Like knockback, the hook sits AFTER
# the handler's thread handoff, not at the brace: the channel must fire on the game thread,
# and a hook at the brace fires once on the packet thread and once again after the handoff.
path = os.path.join(TREE, "net/minecraft/client/multiplayer/ClientPacketListener.java")
if os.path.exists(path):
    text = read(path)
    if "MeteorGameViews.suggestions" in text:
        print("  [SKIP] suggestions: already installed")
        results["suggestions"] = "already"
    else:
        method = re.search(
            r"public void handleCommandSuggestions\(\s*(?:final )?ClientboundCommandSuggestionsPacket (\w+)\) \{\n",
            text)
        if not method:
            print("  [FAIL] suggestions: handleCommandSuggestions anchor not found")
            results["suggestions"] = "failed"
        else:
            packet = method.group(1)
            handoff = re.compile(
                r"(PacketUtils\.ensureRunningOnSameThread\("
                + packet
                + r", this, this\.minecraft\.packetProcessor\(\)\);\n)")
            placed = handoff.search(text, method.end())
            if not placed:
                print("  [FAIL] suggestions: the handler's thread handoff not found")
                results["suggestions"] = "failed"
            else:
                block = (
                    "        // Meteor start: modules see the server's command completions (the TabScan, the plugins scan).\n"
                    "        incari.client.modules.MeteorGameViews.suggestions(" + packet + ");\n"
                    "        // Meteor end\n")
                text = text[: placed.end()] + block + text[placed.end() :]
                write(path, text)
                print("  [OK]   suggestions: installed after the handler's thread handoff")
                results["suggestions"] = "installed"
else:
    results["suggestions"] = "failed"

# BLOCK_BREAK: the continue-destroy path, where the client actually breaks a block.
results["block-break"] = install(
    "block-break",
    "net/minecraft/client/multiplayer/MultiPlayerGameMode.java",
    r"public boolean continueDestroyBlock\(\s*(?:final )?BlockPos (\w+)",
    None,
    template=(
        "        // Meteor start: modules can cancel the break.\n"
        "        if (incari.client.modules.MeteorGameViews.blockBreak({0})) {{\n"
        "            return false;\n"
        "        }}\n"
        "        // Meteor end"),
)

installed = [k for k, v in results.items() if v == "installed"]
failed = [k for k, v in results.items() if v == "failed"]
print(f"\ninstalled: {', '.join(installed) or 'none'}")
if failed:
    print(f"FAILED (skipped): {', '.join(failed)}")
    print("Nothing is committed. Paste the failure lines and the missing anchors will be adapted.")
    sys.exit(2)

if not installed:
    print("Nothing installed and nothing failed: every hook is already in the tree.")
    sys.exit(0)

subprocess.run(["git", "add", "-A"], cwd=os.path.join(ROOT, "work/client"), check=True)
# The installed hooks may be byte-identical to what the tree already has (the patches carry
# them), and a commit with nothing staged exits 1: that's a no-op, not a failure.
staged = subprocess.run(
    ["git", "diff", "--cached", "--quiet"],
    cwd=os.path.join(ROOT, "work/client"),
).returncode
if staged == 0:
    print("\nThe installed hooks match the tree: nothing to commit.")
else:
    subprocess.run(
        ["git", "commit", "-m",
         "meteor: fire the port's event channels (chat, packets, move, knockback, break)"],
        cwd=os.path.join(ROOT, "work/client"),
        check=True,
    )
    print("\nCommitted to work/client. Now bake it into patches/:")
    print("    ./incari rebuild")
    print("Then commit the regenerated patches/ in the repo and rebuild:")
    print("    ./gradlew :app-web:teavm -Pteavm.release")
sys.exit(0)
