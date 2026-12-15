# Auto Nametag

Uses nametags on the entities around you. Status: FULL (rename detection off).

Mirrors Meteor's `AutoNametag` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoNametag.java).

## What works

- Finds a name tag in the hotbar, picks the nearest living non-player target, turns toward it through the rotations manager, and uses the held item with the crosshair on it; a bounded 64-entry cooldown table keeps one use per entity per window.

## Gaps

- Meteor's entity-type whitelist becomes the living-non-player filter, and the re-nametag toggle can't tell an already-named entity from a plain one (custom-name reads, P-26).

## Testing

Hold name tags, stand in a cow pen, enable the module: each animal gets one tag per cooldown window. Watch the hotbar count drop by one per animal.
