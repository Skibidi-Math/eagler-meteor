# Module Infos

Lists your enabled modules with their live info string. Status: FULL-ish (the info-string registry is the gap).

Mirrors Meteor's `ModuleInfosHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/ModuleInfosHud.java).

## What works

- One line per enabled, non-always-on module, rebuilt only when the module system's revision moves or the count toggle changes, with the number of enabled modules beside each name (the closest thing the framework offers to Meteor's info string today). Background panel, accent tone, HUD-editor drag.

## Gaps

- Meteor appends each module's live info (Kill Aura's target, Timer's multiplier); the framework's `Module` has no getInfoString-style surface yet, so the element shows the count and documents the info-string registry as the remaining gap - the port's modules will fill it in as the registry lands.

## Testing

Enable a few modules: each appears with its count beside the name. Toggle one off: the list updates within a tick. Switch the count toggle and watch the lines rebuild.
