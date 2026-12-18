# Auto Armor

Equips your best armor pieces from the inventory.

Mirrors Meteor's `AutoArmor` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AutoArmor.java).

## Port status

Works: scores every carried piece by enchantments (preferred protection tripled, blast protection forced onto leggings with blast-prot-leggings, mending double weight) plus a fixed material rank (netherite > diamond > turtle helmet > iron/golden > chainmail > leather), compares against what you wear, swaps the better piece in one per delay window, keeps cursed pieces and your elytra in place (ignore-elytra), and with anti-break pulls pieces about to break into an empty slot first.
Gaps: avoided-enchantments is a fixed binding-curse/frost-walker pair (no list settings), attribute values are not on the slot view so the material rank is fixed (P-25 adjacent), and preferred protection is a choice, not Meteor's full list.

## Testing

Fill your inventory with mixed armor sets and enable Auto Armor: the best pieces should equip one per delay window and the worst should land back in your inventory.
