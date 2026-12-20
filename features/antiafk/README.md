# AntiAFK

Performs actions to prevent getting kicked while AFK.

Mirrors Meteor's `AntiAFK` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AntiAFK.java).

## What it does

Meteor's action set on the port's surfaces: random jumps and hand swings, sneaking in short
bursts (the movement keys' sneak), a spin fed to the server through the rotation queue (or to
the client's view with spin mode Client), random or sequential hotbar switches on a timer, and
chat messages from a `;`-separated list on a timer, in order or randomly.

## Port status: FULL-ish

Everything listed works. Two gaps: strafing holds the movement keys themselves, which the port
can't press yet (docs/meteor/PATCHES.md, P-17 input injection) — the setting warns when enabled
and does nothing; the message list is one StringSetting until text lists render (the settings
screen doesn't render StringSetting yet, so edit it through the config file).

## Testing

On your own server: stand still with the module on for longer than the server's AFK kick time.
Watch for the jumps and the spin in the F3 debug angles; with spin mode Server your view stays
put while the server sees you turn. Enable send-messages with a short delay and confirm the
messages land without a kick.
