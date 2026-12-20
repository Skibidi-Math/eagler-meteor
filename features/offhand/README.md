# Offhand

Allows you to hold specified items in your offhand.

Mirrors Meteor's `Offhand`
(`src/main/java/meteordevelopment/meteorclient/systems/modules/combat/Offhand.java`).

## Port status

- The chosen item (end crystal, golden apples, totem, shield, potion) is kept in the offhand, with
  Meteor's switch delay between swaps and the hotbar toggle for where it may come from.
- The totem lock: while your health plus absorption, minus what a fall from here can still take,
  sits under Min health, a totem is swapped in ahead of anything else. The falling toggle predicts
  from the fall distance.
- Sword habits: right-gapple (with its sword-only half), always-gap-on-sword, always-pot-on-sword
  and sword-pot swap an enchanted golden apple or a potion in on the same conditions Meteor uses,
  reading the click off the CLICK channel, which only fires with no screen open — the guard
  Meteor applies itself.

Gaps: the explosion half of Meteor's damage prediction reads incoming explosion packets, which
the facade can't see yet (docs/meteor/PATCHES.md, P-25), so explosions don't lock the totem. The
elytra toggle waits on the gliding flag read (P-17) and does nothing until then. Meteor asks
AutoTotem whether it locked the offhand before a swap; the port has no cross-module reads, so the
swap goes ahead.

## Testing

On your own server: enable the module with an end crystal anywhere in your inventory — it swaps
into the offhand within the delay. Hold a sword, right-click, and with sword-gapple on an
enchanted golden apple takes over; drop below the health threshold carrying a totem and the totem
locks in. Toggle hotbar off and put the crystal in the hotbar: it must stay put.
