# Auto City

Mines the block next to someone's feet so they fall.

Mirrors Meteor's `AutoCity` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AutoCity.java).

## Port status

Works: picks the nearest player in range, finds a side cell of their feet that is solid with a replaceable cell below, places obsidian support under it (with support on), selects a diamond/netherite pickaxe and rotates onto the block; silent switch swaps back after.
Gaps: the mine step needs the block-attack packet hook (P-27, Meteor's ServerboundPlayerActionPacket START/STOP_DESTROY via gameMode.startPrediction); the module logs one warning and stops there until the hook lands. No render, no chat spam.

## Testing

Enable AutoCity near another player standing on a normal block: you should see the pickaxe swap and the rotation; the block itself will not break until P-27 exists.
