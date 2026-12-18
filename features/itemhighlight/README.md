# Item Highlight

Highlights the items you choose inside GUIs.

Mirrors Meteor's `ItemHighlight` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/ItemHighlight.java).

## What works

- The module's shape: a list of item ids to highlight (comma-separated until the settings screen
  learns lists; full ids like `minecraft:totem_of_undying`), an on/off toggle, and the color the
  highlight draws with. The color lookup is a public method ready for the hook.

## Known gaps (hooks)

- The highlight itself. Meteor tints each matching slot as the container screen draws, through
  its GUI slot hooks (P-44). The facade has no slot or container drawing hook — no screen
  inventory access, no per-slot pass — so nothing is repainted today.

## Testing

Enable the module and check its settings screen. The visual check waits for the slot hook: after
it lands, a slot holding a listed item should wash in the chosen color.
