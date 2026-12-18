# Better Beacons

Selects beacon effects unaffected by the beacon's level. Status: PARTIAL (honest stub; needs the container-screen hook P-27 grown to the beacon menu).

Mirrors Meteor's `BetterBeacons` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/BetterBeacons.java).

## What works

- The module exists so the port's list matches Meteor's 1:1, with no settings (Meteor's module has none of consequence here) and no listeners, so it costs nothing.

## Gaps

- Meteor is a pure mixin: it edits the beacon screen's payment-item logic so level-locked effects (Regeneration II and friends) become pickable from a level one beacon, and remembers the last payment item. The port's modules can't touch the beacon screen - container screens have no slot or button access in the facade until the container hook (P-27) grows the beacon menu.

## Testing

Nothing observable until the hook lands, by design. After it: open a level one beacon, put in an iron ingot and pick Regeneration II, which vanilla refuses.
