# Boss Stack

Stacks boss bars to keep your HUD clear.

Mirrors Meteor's `BossStack` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/BossStack.java).

## What works

- Settings that mirror Meteor's: bars with the same name stack into one with an x-count, names
  can hide altogether, and the space between bars tightens.

## Known gaps (hooks)

- Everything the module is for needs the boss-bar rendering (Meteor's `BossBarHealthAccessor`
  and boss-bar hud mixins): Meteor intercepts the iterator that picks which bars draw, the text
  above each bar, and the spacing between them. The facade fires no boss-bar event, so the
  module changes nothing today.

## Testing

Fight two withers (or a server's boss arena) and check the settings screen. The stacking check
waits for the boss-bar hook: after it lands, same-named bars should collapse into one with the
count.
