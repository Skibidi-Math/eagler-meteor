# Bow Spam

Releases a drawn bow at a fixed charge.

Mirrors Meteor's `BowSpam` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/BowSpam.java).

## Port status

Works: while you hold a bow and carry arrows, the module opens the draw with the use action, counts charge ticks itself, and fires the release at the configured charge, resetting when you lower the bow.
Gaps: the facade exposes no item-use state (Meteor reads getTicksUsingItem and calls releaseUsingItem, P-28), so the charge is the module's own counter and the release is a second use action; when-holding-right-click stays inert without use-key state; crossbow spam needs the charged-component read on the slot view (P-31) and is not attempted.

## Testing

Enable Bow Spam, hold a bow with arrows, and aim: it should draw and loose at the charge cadence without you holding right click.
