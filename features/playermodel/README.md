# Player Model

Shows your character on the HUD. Status: PARTIAL (flat stand-in; needs a model draw on the HUD canvas).

Mirrors Meteor's `PlayerModelHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/PlayerModelHud.java).

## What works

- A flat stand-in sized like the model (head disc over a body panel with arms and feet), drawn with the canvas's fills and discs, placeable in the HUD editor like any element, drawn only while the module is enabled.

## Gaps

- Meteor renders a live 3D player model (its own entity renderer over a fake player, scaled onto the HUD, rotating with the camera). The HUD canvas is flat: fills, discs and item icons, no 3D model or player texture, so the element grows a model draw before it can be more than a placeholder.

## Testing

Enable the module: a stylized figure appears at the bottom left and can be dragged and scaled in the HUD editor. Turning your camera changes nothing - that's the known gap, by design until the canvas grows a model draw.
