# Enderman Look

Either stares at every enderman, or never lets your eyes meet one. Status: FULL-ish (angered-state read off).

Mirrors Meteor's `EndermanLook` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/EndermanLook.java).

## What works

- Away mode: watches your view vector against the line to each enderman's head (the same angle test the game's stare check uses) and queues a straight-down rotation on the movement packets at the moment they'd meet, so the server never sees you look at it. Optional stun mode stares back at endermen to freeze them.
- At mode turns toward every enderman's head. The carved-pumpkin-on-head exemption reads the head slot (39) directly.

## Gaps

- Meteor's angered check (`Enderman.isCreepy()`) needs entity state reads (P-26), so stun mode treats every enderman as angered; the pumpkin exemption reads the head slot instead of the game's disguise tag.

## Testing

In an enderman-filled plain with Away on: cross an enderman's gaze; no scream, no aggro. Switch to At: your server-side rotation locks onto the nearest enderman's head.
