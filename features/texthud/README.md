# Text HUD

One line of text with live values dropped in. Status: FULL.

Mirrors Meteor's `TextHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/TextHud.java).

## What works

- A template (text setting, default "FPS: %fps | Health: %health") with the built-in variables the facade can answer: `%fps`, `%health` (hearts plus absorption), `%food`, `%pos` ("x, y, z"). Rebuilt on the module's tick and only when a substituted value or the template changes (pacing like Meteor's update delay), so the draw path hands back a cached string.

## Gaps

- Meteor's element runs Starscript (full expressions, other modules' variables); the port takes the four variables plus literal text until a scripting surface exists. The template is a text setting, edited through the profile config until the settings screen renders text rows.

## Testing

Enable it with the default template: your FPS and health should show. Change the template to `At %pos with %food food` (profile config) and watch it follow you. Outside a world the values read as dashes.
