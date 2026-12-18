# Chams

Tweaks how entities are drawn: through walls, recolored, resized.

Mirrors Meteor's `Chams` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Chams.java).

## What works

- Settings that mirror Meteor's groups: through-walls with a shader color, player model tweaks,
  end-crystal tweaks, and the hand's color, so profiles stay close to Meteor's.

## Known gaps (hooks)

- Everything the module is for needs the render pipeline (P-38): Meteor relaxes the depth test
  for chosen entities through its entity-renderer mixins, scales player and crystal models, and
  recolors the hand through the hand renderer. The facade has no entity render hook, so the
  module changes nothing on screen today.

## Testing

Enable Chams and check the settings screen shows its groups. The visual check waits for the
entity render hook: after it lands, players should draw through walls in the shader color.
