# AutoGap

Automatically eats Gaps or E-Gaps.

Mirrors Meteor's `AutoGap` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoGap.java).

## What it does

The health group eats a golden apple (or an enchanted one when `allow-egap` is on) once health
plus absorption drops under the threshold; the `always` switch eats constantly. The potion group
reads the player's own effects: when Regeneration, Fire Resistance or Absorption has run out (or
is about to, with `before-expiry`), the meal starts, and Fire Resistance and Absorption demand an
E-Gap. While eating, the combat auras are paused, as Meteor does.

## Port status: PARTIAL

Health, always, slots and aura pausing work through the slot views. Gaps: the potion names come
from the effect view's display names, which follow the client's language until the status-effect
hook (docs/meteor/PATCHES.md, P-43) lands; whether the player is already eating needs the
item-use state hook (P-28), so the port re-uses the item each tick the way a held key would.

## Testing

On your own server: drop below the health threshold (20 by default) with gaps in the hotbar —
the meal runs and the slot is restored. Drink a fire resistance potion, wait for it to lapse and
confirm an E-Gap is eaten when available, or a warning-worthy no-op when only plain gaps exist.
