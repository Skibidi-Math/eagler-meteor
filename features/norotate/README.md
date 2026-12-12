# No Rotate

Attempts to block rotations sent from server to client.

Mirrors Meteor's `NoRotate` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/NoRotate.java).

## What it does

Servers (and anticheats) sometimes send a packet that snaps your look. In 26.x that packet is
the clientbound player-rotation packet; while the module is on, the port cancels it on the
packet-receive event before the game applies it, so your view and the movement packets keep the
rotation you chose. Position teleport packets are left alone, as Meteor leaves them: cancelling
those would desync the client.

## Port status: FULL

The cancel is the whole module and the packet-receive event supports it; nothing else is needed.
Position packets pass through untouched.

## Testing

On your own server: run a plugin command that forces your look (or a teleport that spins the
camera) with the module on — your view stays where you left it. Toggle it off and confirm the
same command snaps you again. Watch for anticheat warnings on servers that demand rotations;
that is expected behaviour for this module.
