# Better Tooltips

More useful tooltips: container contents as a grid when you hover the box.

Mirrors Meteor's `BetterTooltips` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/BetterTooltips.java).

## What works

- The container preview: while the pointer hovers an item that holds others (a shulker box, a
  bundle), the port flips the game's tooltip into its grid preview through the framework's
  container-tooltip event, optionally tinted by the box's dye color.

## Known gaps (hooks)

- Meteor's other previews (maps, books, banners, entities in buckets, bundles as stacks), the
  food and status lines, the byte-size line, the hidden-flags restore, the compact shulker
  tooltip, and middle-click to open contents all need item tooltip events the facade doesn't
  fire (Meteor's `ItemTooltipCallback` and tooltip-renderer mixins).
- Meteor's "display when keybind held" can't be honored because a bind's pressed state isn't
  readable through the facade; the choice is always or never.

## Testing

Hover a shulker box with items inside in your inventory: the game's text lines should become a
grid of items. Hover a plain sword and check nothing changes.
