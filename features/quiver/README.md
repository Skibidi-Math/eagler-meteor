# Quiver

Shoots your own tipped arrows at yourself for the effects.

Mirrors Meteor's `Quiver` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/Quiver.java).

## Port status

Works: on enable it checks the safety gates (usable bow including silent-bow from the inventory, open head, min health, on ground, in a hole), collects arrows from the inventory, and cycles: swap the next arrow beside the bow, draw with the use action, pace the draw by the module's own tick counter against the vanilla charge curve, queue a straight-down rotation at the release point, swap the arrow back, and wait the cooldown; check-effects compares your active effects by name; toggles off when the arrows run out and restores your slot.
Gaps: the facade has no use-item state, so the release is the tick the module stops pressing (P-28, Meteor's getTicksUsingItem and releaseUsingItem); tipped arrows cannot be filtered by potion contents (data-component read, P-31) so every arrow counts; the effect list is one choice instead of Meteor's list.

## Testing

Give yourself a bow and a stack of tipped arrows, stand in an obsidian hole, enable Quiver: it should shoot arrows straight down at itself and stop after the last arrow.
