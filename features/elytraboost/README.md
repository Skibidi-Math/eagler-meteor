# ElytraBoost

## What it does

Boosts your elytra as if you used a firework: right-clicking with a firework rocket while gliding
gives you a rocket-strength push along your look direction (a single velocity impulse sized like a
plain rocket's first tick). With **Anti consume** on, the use packets of that click are cancelled
so the server never takes the rocket out of your hand.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/ElytraBoost.java`
- the trigger (rocket held, elytra on chest, no screen), the boost and the anti-consume packet
cancellation.

## Known gaps and how to test

Meteor spawns a real firework rocket entity that carries you the way vanilla does; the port can't
spawn entities (hook P-18), so the push is one impulse. The rocket's **Firework duration** setting
and the launch sound have nothing to apply them to (both P-18). Gliding is inferred from an elytra
on the chest while airborne - the facade has no gliding flag (P-17). **Testing:** wear an elytra,
enable the module, jump and open the glider, then right-click with a rocket: you surge forward and
the rocket stays in your hand with Anti consume on.
