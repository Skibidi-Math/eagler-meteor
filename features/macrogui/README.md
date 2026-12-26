# Macro GUI

DupersUnited's MacroGuiSettingsModule (its MacroGUI) Status: FULL.

Mirrors DupersUnited's MacroGuiSettingsModule (its MacroGUI).


## What works

- `.macrogui record <name>` records what you do inside a GUI - container clicks and buttons pass through and still happen, the mod's own way, nothing held - with the ticks between them; `.macrogui finish` saves it ("Ended recording.", or "No actions recorded, macro was not saved."). The Record Name setting names a recording you didn't.
- `.macrogui run <name>` replays it ("Macro <name> has been enabled."), holding the recorded gaps where the recording has them and the settings where it doesn't - FirstClickDelay before the first step, ClickInterval between the rest, the mod's own fallbacks - and ends with "Macro <name> has completed!" or loops when Looping is on. `.macrogui stop` stops a run ("All GUIMacros are now disabled."). `.macrogui list` and `.macrogui delete <name>` manage them.
- A recorded command re-enters the gate and runs as itself; plain chat goes out as chat.
- The HUD line (Active GUI Macro > name) shows while one runs, or always with the mod's Always Show HUD setting.

## Gaps

- The mod saves macros under DupersUnited/macros/ and plays them on a keybind; the port keeps them in session memory and runs them from chat.
- The mod records the soft close and its GUI packet pauses as steps (pausePackets/resumePackets with a GUI title); the port records the container packets and chat only, and the port's packet pause is Delay Packets' blink.
- The mod's Target GUI setting filters what a recording takes; the port records whatever the events carry.
