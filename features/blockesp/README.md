# Block ESP

DupersUnited's BlockEspModule Status: FULL.

Mirrors DupersUnited's BlockEspModule.


## What works

- Marks every block of the chosen kinds around you through walls: a cube scan on the module's tick (60-tick pace, or sooner after a 16-block move), boxes drawn on the world canvas in the color setting.
- The Blocks setting is the mod's picker as text: ids, comma separated, with or without minecraft:. It starts empty, like the mod's picker - the mod marks nothing until you name blocks.
- Range 16-512 (64 default), like the mod's.

## Gaps

- The mod scans on a background thread and draws marker particles; the port scans on the tick with a looked-at cap, and the particles don't carry.
- The mod's picker screen is the text setting until the port grows a block picker.
