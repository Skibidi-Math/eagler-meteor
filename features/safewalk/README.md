# SafeWalk

## What it does

Prevents you from walking off blocks: with the **Sneak** option on, the module feels for the edge
the way Meteor's sneak mode does - when the box ahead of you, shrunk by **Edge distance** and
extended down a step height, would find no ground, the sneak key is pressed for you and vanilla
mechanics stop you at the edge. **Minimum fall distance** gates shallow curbs out, and **Sneak on
sprint** decides whether sprinting disables the guard.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/SafeWalk.java`
- the sneak-at-edge mode with Meteor's box math (shrunken, step-deep probe) and its settings.

## Known gaps and how to test

Plain SafeWalk clips your movement at the ledge inside the engine's collision, which needs the
collision-shape hook (P-16); until it lands, only the sneak path works - enable the Sneak option -
and the safe-sneak fallback is that same clip hook. The render helpers aren't ported. **Testing:**
enable the module, turn Sneak on, and walk a high ledge: you stop at the edge and can peek over by
letting go; walk a curb and confirm it doesn't snag you.
