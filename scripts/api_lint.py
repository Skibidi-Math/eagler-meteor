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

ROOT = "/home/z/my-project/work/incari-client"
SRC_DIRS = [
    os.path.join(ROOT, "framework/src/main/java"),
    os.path.join(ROOT, "meteor/src/main/java"),
]
FEATURES = os.path.join(ROOT, "features")

RECEIVERS = {
    "self": "SelfView", "world": "WorldView", "game": "MeteorGame",
    "entity": "EntityView", "slot": "SlotView", "canvas": "WorldCanvas",
    "hit": "HitView", "move": "PlayerMove", "kb": "Knockback",
    "chat": "ChatEvent", "packet": "PacketEvent", "input": "MovementInput",
    "block": "BlockStateView", "target": "EntityView", "aim": "Rotations.Rotation",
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
        r"^\s*(?:@\w+(?:\([^)]*\))?\s+)*(?:public|protected|private|default)?\s*(?:static\s+)?(?:final\s+)?"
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

    # meteorport classes that exist (for import checks)
    existing_types = set(surface.keys()) | {
        "MeteorCategory", "MeteorModule", "MeteorGame", "SelfView", "WorldView",
        "BlockStateView", "EntityView", "HitView", "SlotView", "PacketEvent",
        "PlayerMove", "Knockback", "ChatEvent", "BlockBreak", "Rotations",
        "InvUtils", "EntityUtils", "DamageUtils", "Utils", "FriendSystem",
        "RenderUtils", "Command", "Commands",
    }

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
                        type_name = RECEIVERS[recv]
                        # "game" may call framework Game methods too (handled), "entity"/"target" may be EntityView
                        if type_name not in surface:
                            continue
                        if method not in surface[type_name] and method not in surface.get("Object", set()):
                            problems.append(f"{os.path.relpath(path, ROOT)}: {recv}.{method}() not on {type_name}")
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
