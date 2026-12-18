# Storage ESP

Outlines the storage blocks around you: chests, barrels, shulkers, ender chests and the furnace
family.

Mirrors Meteor's `StorageESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/StorageESP.java).

## What works

- A scan of the blocks around the player every scan-interval ticks (radius and vertical range
  settings), marking blocks whose block entity names a storage family: chests and trapped chests
  in their own colors, shulker boxes, ender chests, and the gray family (furnaces, hoppers,
  droppers, dispensers, brewing stands, crafters, decorated pots, chiseled bookshelves).
- Boxes with per-family colors, an optional tracer to each container (through `WorldCanvas.line`,
  hook P-32), and a distance fade.
- Flat arrays carry the scan between ticks; the render loop allocates nothing.

## Known gaps (hooks)

- Meteor's storage-block list becomes fixed families with toggles; a custom list needs the
  settings screen to learn lists.
- The shader mode needs the render pipeline (P-38); boxes only.
- Hide-opened and the opened color need a block-interact event the facade doesn't fire (P-50).
- A double chest draws as two cells, since the port can't read the chest's facing state.

## Testing

Place chests, a barrel, a hopper and a shulker box near you, enable Storage ESP, and check each
draws in its family color. Walk away and check the fade.
