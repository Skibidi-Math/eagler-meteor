# Offhand

Allows you to hold specified items in your offhand, Meteor's Offhand.

Mirrors Meteor's `Offhand`
(src/main/java/meteordevelopment/meteorclient/systems/modules/combat/Offhand.java).

## Port status

- The chosen item is kept in the offhand and swapped in from the inventory, with the switch
  delay, hotbar toggle, totem lock on the health threshold and on elytra flight, and the gapple
  and potion right-click/sword toggles.
- Known gaps: the damage prediction behind `falling` and `explosion` needs the damage hooks
  (docs/meteor/PATCHES.md, P-09 and P-25) - the lock reads raw health; the Auto Totem lock check
  can't reach the other module; item-use state isn't readable (P-17).

## Testing

On your own server: enable the module, drop your health under the threshold, and watch the
totem land in the offhand; toggle the item setting and repeat.
