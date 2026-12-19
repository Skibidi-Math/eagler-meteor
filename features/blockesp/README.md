# Block ESP

Renders the blocks you name through walls, Meteor's Block ESP.

Mirrors Meteor's `BlockESP`
(src/main/java/meteordevelopment/meteorclient/systems/modules/render/BlockESP.java).

## Port status

- Renders the enabled block groups as world-space boxes through walls, with the module's
  render settings the facade supports.
- Known gaps: arbitrary block-list entries need the block-list setting the framework lacks;
  group coverage follows the port's block-selection pattern (see Xray).

## Testing

On your own server: enable the module, place blocks of a chosen group nearby, and check the
boxes draw through walls.
