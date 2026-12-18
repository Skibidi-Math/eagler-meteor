# Better Tab

Various improvements to the tab list.

Mirrors Meteor's `BetterTab` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/BetterTab.java).

## What works

- Settings that mirror Meteor's: tablist size and column height, self highlight with its color,
  friend highlight, accurate latency, gamemode tags.

## Known gaps (hooks)

- Everything the module is for needs the tab list: Meteor rewrites each entry's display
  name through its tab-overlay mixin (`PlayerTabOverlayListAccessor`), asks the friend system per
  entry, and raises the list's caps. The facade has no tab-list hook — no entries, no per-player
  ping or gamemode, no way to restyle what the game draws — so the module changes nothing today.

## Testing

Enable the module and check its settings screen. The visual check waits for the tab-list hook:
after it lands, your name should draw in the highlight color and the list should hold more
players per column.
