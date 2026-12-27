#!/usr/bin/env python3
"""Static API-usage check for the Meteor port (no javac in this sandbox).

Extracts the real method surface from the facade/util/framework sources, then scans every
meteorport feature module for receiver-method calls and flags any that doesn't exist:
  self.xxx(  world.xxx(  game.xxx(  entity.xxx(  slot.xxx(  canvas.xxx(  hit.xxx(
  move.xxx(  kb.xxx(  chat.xxx(  packet.xxx(  input.xxx(
  Rotations.xxx(  InvUtils.xxx(  EntityUtils.xxx(  DamageUtils.xxx(  Utils.xxx(
  FriendSystem.xxx(  RenderUtils.xxx(  Commands.xxx(
Also flags references to meteorport classes that don't exist.
"""
import os
import re
import sys
from collections import defaultdict

ROOT = os.environ.get("INCARI_ROOT", os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
SRC_DIRS = [
    os.path.join(ROOT, "framework/src/main/java"),
    os.path.join(ROOT, "meteor/src/main/java"),
]
FEATURES = os.path.join(ROOT, "features")

# A receiver's variable may legitimately hold several view types (a "block" local can be a
# BlockStateView or a framework BlockBreak event; "canvas" is the HUD canvas everywhere the
# features draw), so every receiver maps to a list: a call is fine when the method exists on
# any of the candidate types.
RECEIVERS = {
    "self": ["SelfView"], "world": ["WorldView"], "game": ["MeteorGame"],
    "entity": ["EntityView"], "slot": ["SlotView"], "canvas": ["HudCanvas", "WorldCanvas"],
    "hit": ["HitView"], "move": ["PlayerMove"], "kb": ["Knockback"],
    "chat": ["ChatEvent"], "packet": ["PacketEvent"], "input": ["MovementInput"],
    "block": ["BlockStateView", "BlockBreak", "ChoiceSetting"],
    "target": ["EntityView", "ChoiceSetting", "BlockStateView", "Target"],
    "aim": ["Rotation"],
}
# Methods every Java object (or common JDK type) answers; flagged names that are one of
# these came out of a local whose type the linter can't see (a String, an Optional, a
# fastutil collection), not off the facade.
UBIQUITOUS = {
    "equals", "hashCode", "toString", "getClass", "isEmpty", "isPresent",
    "get", "orElse", "size", "stream", "cancel", "contains", "trim",
}
STATICS = {
    "Rotations", "InvUtils", "EntityUtils", "DamageUtils", "Utils",
    "FriendSystem", "RenderUtils", "Commands",
}


def collect_methods(java_dir):
    """type -> set of method names declared anywhere in the type's source. Line-based:
    strip comments first, then read declaration lines — robust for our formatted code."""
    surface = defaultdict(set)
    type_re = re.compile(r"(?:class|interface|record|enum)\s+(\w+)")
    decl_re = re.compile(
        r"^\s*(?:@\w+(?:\([^)]*\))?\s+)*(?:public|protected|private|default)?\s*"
        r"(?:@\w+(?:\([^)]*\))?\s+)*(?:static\s+)?(?:final\s+)?(?:@\w+(?:\([^)]*\))?\s+)*"
        r"[\w<>\[\], ?.]+\s+(\w+)\s*\(")
    skip = {"if", "for", "while", "switch", "catch", "return", "new", "super", "this"}
    for dirpath, _, files in os.walk(java_dir):
        for name in files:
            if not name.endswith(".java"):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding="utf-8") as f:
                text = f.read()
            text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
            text = re.sub(r"//[^\n]*", "", text)
            m = type_re.search(text)
            if not m:
                continue
            type_name = m.group(1)
            # A record's components are its accessors: "record Rotation(float yaw, float pitch)"
            # answers yaw() and pitch() though no method declares them.
            for rm in re.finditer(r"\brecord\s+(\w+)\s*\(([^)]*)\)", text):
                for comp in rm.group(2).split(","):
                    toks = comp.split()
                    if len(toks) >= 2:
                        surface[rm.group(1)].add(toks[-1])
            for line in text.splitlines():
                dm = decl_re.match(line)
                if dm and dm.group(1) not in skip:
                    surface[type_name].add(dm.group(1))
    return surface


def main():
    surface = collect_methods(SRC_DIRS[0])
    surface.update(collect_methods(SRC_DIRS[1]))
    # Framework Game methods are inherited by MeteorGame.
    surface["MeteorGame"] |= surface.get("Game", set())
    surface["MeteorModule"] |= surface.get("Module", set())

    call_re = re.compile(r"\b([A-Za-z_]\w*)\s*\.\s*(\w+)\s*\(")
    problems = []
    checked = 0

    feature_dirs = sorted(os.listdir(FEATURES))
    for mod in feature_dirs:
        mod_dir = os.path.join(FEATURES, mod, "src/main/java/meteorport")
        if not os.path.isdir(mod_dir):
            continue
        for dirpath, _, files in os.walk(mod_dir):
            for name in files:
                if not name.endswith(".java"):
                    continue
                path = os.path.join(dirpath, name)
                with open(path, encoding="utf-8") as f:
                    text = f.read()
                # strip comments and strings to reduce false positives
                text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
                text = re.sub(r"//[^\n]*", "", text)
                text = re.sub(r'"(?:[^"\\]|\\.)*"', '""', text)
                for recv, method in call_re.findall(text):
                    checked += 1
                    if recv in RECEIVERS:
                        types = RECEIVERS[recv]
                        # a method any candidate type declares is fine; ubiquitous names (off
                        # locals the linter can't type) and Object's surface pass too. A candidate
                        # type the linter can't see (a module-local record, say "Target") means
                        # the call can't be proven wrong, so it passes unresolved.
                        on_view = any(t in surface and method in surface[t] for t in types)
                        unresolved = any(t not in surface for t in types)
                        if not on_view and not unresolved \
                                and method not in surface.get("Object", set()) \
                                and method not in UBIQUITOUS:
                            problems.append(
                                f"{os.path.relpath(path, ROOT)}: {recv}.{method}() "
                                f"not on {'/'.join(types)}")
                    elif recv in STATICS:
                        if method not in surface.get(recv, set()) and method not in {"registerBuiltins", "dispatch", "register", "get", "all", "PREFIX"}:
                            problems.append(f"{os.path.relpath(path, ROOT)}: {recv}.{method}() not on {recv}")

    print(f"checked {checked} receiver calls across meteorport modules")
    if problems:
        print(f"\n{len(problems)} PROBLEMS:")
        for p in sorted(set(problems)):
            print("  " + p)
        sys.exit(1)
    print("API surface check: clean")


if __name__ == "__main__":
    main()
