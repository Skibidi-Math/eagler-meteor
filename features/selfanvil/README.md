# Self Anvil

Automatically places an anvil on you to prevent other players from going into your hole,
Meteor's Self Anvil.

Mirrors Meteor's `SelfAnvil`
(src/main/java/meteordevelopment/meteorclient/systems/modules/combat/SelfAnvil.java).

## Port status

- Clicks an anvil from the hotbar into the cell above your head against a solid neighbour, with
  the rotation queued server-side, then toggles itself off.
- Known gaps: the anvil screen cancellation needs a screen-open event the framework doesn't
  have; only the plain anvil is matched; packet placement without a support block needs P-26.

## Testing

On your own server: enable the module with an anvil in the hotbar and see it place above your
head and switch itself off.
