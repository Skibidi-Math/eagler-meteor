# Stash Finder

Remembers where storage blocks cluster. Status: FULL-ish (session memory only).

Mirrors Meteor's `StashFinder` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/StashFinder.java).

## What works

- Each tick the player's chunk (radius setting around them) is scanned once per session for storage block entities (chests, trapped chests, barrels, shulker boxes, ender chests, hoppers, furnaces, dispensers, droppers); a chunk crossing the minimum count is kept in a bounded 256-entry remembered list with its position, count and dimension. The stashes draw as boxes on the world canvas and new ones announce themselves.

## Gaps

- Persistence: Meteor saves the stash list to a JSON file; the port keeps it in memory for the session (the browser's storage writes are the framework's to own). The per-chunk GUI table becomes messages, and the spawn-distance filter has no spawn position read. The support-block blacklist is simplified away.

## Testing

Scatter five chests within a few blocks, walk past them: a "Stash: 5 storages around x, y, z" message appears once and a gold box marks the cluster. Re-entering the chunk doesn't re-report until re-enable.
