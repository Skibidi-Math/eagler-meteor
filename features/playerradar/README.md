# Player Radar

Lists the players in your visual range, nearest first. Status: FULL.

Mirrors Meteor's `PlayerRadarHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/PlayerRadarHud.java).

## What works

- One line per player within the range setting, nearest first, capped by the limit: name, optional distance, and an F for friends (the port's friend system). Rebuilt on the module's tick into a bounded buffer; the draw path only reads it, so nothing allocates per frame. Hidden with no players, sample lines in the HUD editor.

## Gaps

- Meteor's element has per-line color choices, health bars and a ping column; the port's single accent tone and name+distance lines carry the same facts, and ping per player needs a wider entity view.

## Testing

Join a server with friends online and enable it: names appear nearest first with distances, friends marked. Walk toward someone and watch their line rise to the top. Drag it in the HUD editor.
