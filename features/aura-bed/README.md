# Bed Aura

Places and detonates beds next to a player where beds explode.

Mirrors Meteor's `BedAura` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/BedAura.java).

## Port status

Works: disables in the Overworld; ranks the cells around the target's head by bed blast damage (BED_POWER, both bed halves checked against you and them), places a bed from the hotbar with the rotation pointing its second half away, finds any placed bed passing the gates and clicks it to set the explosion off; auto-move pulls beds into the chosen hotbar slot; strict-direction, anti-suicide, swing and render included.
Gaps: pause-on-eat and pause-on-drink need the item-use state (P-28) and only piggyback on pause-on-mine until then; armor-aware damage needs P-25; charges state on the bed itself is not read.

## Testing

On a Nether server with another player nearby, enable Bed Aura with beds in your inventory: it should place a bed at their head and detonate it.
