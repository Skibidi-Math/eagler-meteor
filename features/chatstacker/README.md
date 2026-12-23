# Chat Stacker

DupersUnited's ChatStackerModule Status: FULL.

Mirrors DupersUnited's ChatStackerModule.


## What works

- A line repeating within the last dozen messages is cancelled, so the line shows once - the mod's stacking.
- Duplicate blank lines in a row collapse to one; separator runs (`-`, `=`, `+`, `*`, `_`, `~`) pass through untouched. Both the mod's rules.

## Gaps

- The mod's grey `(n)` count and the removal of the older copy need a hook into the chat's display history (PATCHES backlog); the port keeps the first copy and drops the repeats without the badge.
