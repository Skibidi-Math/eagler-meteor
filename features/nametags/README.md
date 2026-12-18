# Nametags

Draws its own tags over players, mobs and items: name, health, distance and the held item.

Mirrors Meteor's `Nametags` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Nametags.java).

## What works

- Tags drawn on the overlay event with the framework's world projection, scaled down with
  distance like the game's own tags, and a scale setting on top.
- Name, colored health (green, amber, red by share, absorption counted), distance in meters, and
  the held item's icon via the canvas.
- Group toggles, range, ignore-self, background and name colors.
- Strings are built once a tick into a per-entity cache; the render loop only reads.

## Known gaps (hooks)

- Meteor draws its tags in world space; the port projects them onto the overlay canvas instead,
  whose text and item draws already work, so the world-space text hook (P-36) isn't needed here.
- Other players' ping, gamemode, armor and off-hand rows need a wider entity view (P-47, Meteor
  reads them off `PlayerInfo` and the player's inventory).
- Enchantment and durability lines under the items: the same gap.
- Meteor's ignore-friends draws friends in the friend color; the port has no per-entity friend
  color hook, so friends draw normally.

## Testing

Join a server with a second account or spawn mobs, enable Nametags, and check tags follow
entities and shrink with distance. Hurt a mob to watch the health line change color.
