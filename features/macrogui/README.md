# Macro GUI

DupersUnited's MacroGuiSettingsModule (its MacroGUI) Status: FULL.

Mirrors DupersUnited's MacroGuiSettingsModule (its MacroGUI).


## What works

- `.macrogui record <name> [title]` records what you do inside a GUI: container clicks and buttons (held like Delay Packets holds them), chat lines and commands, with the ticks between them. `.macrogui finish` saves it; the mod's End Recording.
- `.macrogui run <name>` replays it on the recorded delays: packets go out again through the facade, a recorded command re-enters the gate and runs as itself, plain chat goes out as chat. `.macrogui list` and `.macrogui delete <name>` manage them - the mod's `/du macrogui record|finish|run`.
- The HUD line (Active GUI Macro > name) shows while one runs, or always with the mod's Always Show HUD setting.

## Gaps

- The mod saves macros under DupersUnited/macros/ and plays them on a keybind; the port keeps them in session memory and runs them from chat until profiles carry them and the keybind grows.
- The mod records the soft close and packet pauses as steps; the port records the container packets and chat only.
