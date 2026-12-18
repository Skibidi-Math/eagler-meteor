# Compass HUD

A horizontal compass strip that follows your heading. Status: FULL.

Mirrors Meteor's `CompassHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/CompassHud.java).

## What works

- The eight compass points laid across the strip by their bearing against your heading (the framework player view's heading, degrees clockwise from north); the point nearest the center is the one you face, north drawn in the theme's warning tone like Meteor's red north, with a small center marker. Fixed size, constant labels, no allocation in the draw path.

## Gaps

- Meteor's element rotates a needle with smooth partial-tick motion; the port's strip moves in whole HUD refreshes (ADR 0030), which reads the same but moves slightly less smoothly.

## Testing

Enable it and turn in place: the strip slides so the facing letter sits under the center mark, N turning red as you face north. In the HUD editor it shows a sample heading.
