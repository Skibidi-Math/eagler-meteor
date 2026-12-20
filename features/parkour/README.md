# Parkour

## What it does

Automatically jumps at the edges of blocks: while you walk on the ground and neither jump nor
sneak, the module checks whether your footbox - shrunk by **Edge distance** and pushed half a block
down - would find nothing to stand on if you took one more step; when that happens it jumps for
you, so you leave the edge at the last possible moment.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Parkour.java`
- the edge-distance trigger with Meteor's 0.001 default and the same jump call; corner sampling
stands in for the engine's collision scan.

## Known gaps and how to test

No known behavior gaps beyond the sampling: the ground read goes through the facade's block views
(five sample points instead of the engine's box sweep), so corners can differ by a hair. Note
Incari may block input reads with screens open; the module also skips while a screen is open.
**Testing:** enable the module and sprint toward a ledge - you jump exactly at the edge instead of
falling; build a one-block-wide bridge and watch it fire at every gap.
