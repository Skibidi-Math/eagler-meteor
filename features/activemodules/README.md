# Active Modules

Lists the modules you have on. Status: FULL.

Mirrors Meteor's `ActiveModulesHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/ActiveModulesHud.java).

## What works

- One line per enabled, non-always-on module, rebuilt on the module's tick and only when the module system's revision has moved (a toggle or profile load), so the draw path reads finished strings and allocates nothing per frame. Alphabetical sort toggle, background panel, accent tone for the names; the HUD editor drags it like any element.

## Gaps

- Meteor draws per-module right-click options on the element and colors modules by their category; the port's single accent tone and fixed order (menu or alphabetical) covers the display half.

## Testing

Enable it, toggle a few modules on and off: the list follows within a tick, no flicker. Switch alphabetical on and watch the order change; drag it in the HUD editor.
