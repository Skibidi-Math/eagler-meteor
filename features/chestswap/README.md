# ChestSwap

Automatically swaps between a chestplate and an elytra.

Mirrors Meteor's `ChestSwap` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/ChestSwap.java).

## What it does

Toggling the module swaps the chest slot: an elytra on means the best chestplate comes on (the
`chestplate` preference picks diamond, netherite, or one first), anything else means the elytra
does. With `stay-on` the module keeps running and swaps on every toggle instead of turning off,
exactly Meteor's behaviour; `close-inventory` sends the inventory close after the swap.

## Port status: FULL-ish

The whole swap works through `swapSlots` between the chest slot (38) and the elytra or
chestplates found in the inventory. One gap: Meteor sends the container-close packet itself; the
port asks the facade to close any open screen, which covers the common case and does nothing
when no screen is open.

## Testing

On your own server: wear an elytra, toggle the module — your best chestplate is on and the elytra
is in your inventory. Toggle again — the elytra flies back on. Try both preference modes with
both a diamond and a netherite chestplate in the inventory.
