# Anchor

## What it does

Stops your movement completely over a hole and pulls you in: when you stand above a hole (bedrock
or obsidian walls and floor) and look down past **Min pitch**, the horizontal motion of every
physics step is replaced by a slide toward the hole's centre, and with **Pull** on a steady
downward pull joins it. **Cancel jump in hole** flattens your upward velocity so you can't hop out.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Anchor.java`
- the hole scan (bedrock, obsidian, crying obsidian), the pitch gate, the clamp of the slide to
0.05 blocks per tick and the jump-cancel mirror Meteor's logic through the MOVE event.

## Known gaps and how to test

Hole blocks are matched by id through the facade, so partial shapes count as solid; the pull speed
is per second as the setting says (Meteor applies it per tick). **Testing:** build a 1x1 hole with
an obsidian floor, walk over it looking down: you stop, centre and settle in. Toggle Pull and watch
the descent; turn on Cancel jump in hole and confirm jumping does nothing while over the hole.
