# DupersUnited parity: every module, command and keybind, and where it lives

The dupers round's contract: a tutorial for the mods (dupersunited's videos, the FAQ's steps)
runs the same here. The mod is DupersUnited's [dupersunited-mod](https://github.com/DupersUnited/dupersunited-mod)
(v1.0.8 at port time; Minecraft 26.2 Fabric, its own module system, its own ClickGUI on **K**).
Its UI Utils (MrBreakNFix) and Pay Everyone (aurickk) map onto Firewall and Pay All.

## How to follow a tutorial here

| The tutorial says | What happens here |
| --- | --- |
| Press Right Shift (Meteor's GUI) | The meteor menu opens: the port's modules, the dupers ones included. |
| Press K (the mod's ClickGUI) | The same meteor menu, DupersUnited's own key (Incari - Dupers - Click GUI in Controls). |
| Type `/du` | The meteor menu opens, the mod's bare command. |
| Type `/du <subcommand> ...` | Runs as the port's `.<command>`, the name mapped below. |
| Type `.<command> ...` | Runs directly; `.` is Meteor's prefix. |
| Click the GUI Utils buttons on a container | The same work lives in the commands: `.savegui`, `.restoregui`, `.desync`, `.click`, `.button`, `.wait`, and the game's own chat already works inside containers. |

## The mod's modules

| The mod's module | Here | Status |
| --- | --- | --- |
| AutoLogin | [Auto Login](../../features/autologin/README.md) | FULL |
| AutoReconnect | [Auto Reconnect](../../features/autoreconnect/README.md) (waits on P-22 as Meteor's does) | ships |
| AutoSprint | [Toggle Sprint](../../features/togglesprint/README.md) / [Sprint](../../features/sprint/README.md) | ships |
| AnySign | [Any Sign](../../features/anysign/README.md) | STUB (P-21) |
| BetterTab | [Better Tab](../../features/bettertab/README.md) | ships |
| BlockESP | [Block ESP](../../features/blockesp/README.md) | FULL |
| BookBot | [Book Bot](../../features/bookbot/README.md) | ships |
| BrandSpoof | [Brand Spoof](../../features/brandspoof/README.md), same work as Server Spoof's Spoof brand | STUB (P-24) |
| ChatStacker | [Chat Stacker](../../features/chatstacker/README.md) | FULL (no count badge; needs a chat-history hook) |
| ClickSlot | [ClickSlot](../../features/clickslot/README.md) | FULL |
| Cosmetics | Incari's own [Cosmetics](../adr/0062-cosmetics-and-recording.md) wardrobe | ships |
| Esp | [ESP](../../features/esp/README.md) | ships |
| FreeLook | [Free Look](../../features/freelook/README.md) | ships |
| Freecam | [Freecam](../../features/freecam/README.md) | ships |
| FullBright | [Fullbright](../../features/fullbright/README.md) | ships |
| GUIUtils | The commands (see the table above); the on-screen buttons need a screen hook | commands |
| HidePlayers | [Hide Players](../../features/hideplayers/README.md) | STUB (P-38) |
| HudModule | [HUD](../../features/enabledmodules/README.md) | FULL |
| InvDrop | [Drop All](../../features/dropall/README.md) | FULL |
| MacroGuiSettings | [Macro GUI](../../features/macrogui/README.md) | FULL |
| NickModule | [Name Changer](../../features/namechanger/README.md) | FULL in chat (tab/skin wait on P-44) |
| NoFallModule | [No Fall](../../features/nofall/README.md) | ships |
| NoRenderModule | [No Render](../../features/norender/README.md) | ships |
| NoTextureRotations | [No Texture Rotations](../../features/notexturerotations/README.md) | FULL |
| PacketDelayModule | [Delay Packets](../../features/delaypackets/README.md) | FULL |
| PacketLoggerModule | [Packet Logger](../../features/packetlogger/README.md) | ships |
| PayAllSettingsModule | [Pay All](../../features/payall/README.md) | FULL |
| PropagandaModule | [Propaganda](../../features/propaganda/README.md) | FULL (text plates, no textures) |
| RpBypass | [Rp Bypass](../../features/rpbypass/README.md), same work as Server Spoof's Spoof resource pack | STUB (P-24) |
| ServerAlertsModule | [Server Alerts](../../features/serveralerts/README.md) | FULL (bundled list; the live fetch is the platform's) |
| SpamModule | [Spam](../../features/spam/README.md) | ships |
| TpsCounterModule | [TPS Counter](../../features/tpscounter/README.md) | FULL |
| VanillaFlyModule | [Vanilla Fly](../../features/vanillafly/README.md) | FULL client-side (ability writes wait on P-17) |
| WarnUnsafeModule | [Warn Unsafe Mods](../../features/warnunsafe/README.md) | FULL |
| WatermarkModule | [Watermark](../../features/watermark/README.md) | FULL |

## The mod's commands (`/du <name>` → the port's)

| The mod's | The port's | Notes |
| --- | --- | --- |
| `/du click-slot` | `.clickslot` | the slot, count and delay carry over |
| `/du drop` | `.drop` | |
| `/du dupe` | `.dupe` | the fake ban screen, DonutSMP only |
| `/du help` | `.help` | |
| `/du keybinds` | `.binds` | |
| `/du kick` | `.kick` | the port takes `pos` or `chat` |
| `/du macrogui` | `.macrogui` | record, finish, run, list, delete |
| `/du module` | `.toggle` / `.modules` | `/du module toggle X` rewrites to `.toggle X` |
| `/du nbt` | `.nbt` | the data prints as one line; the mod's editor screen waits on a screen hook |
| `/du new-commands` | — | needs a commands-packet hook (PATCHES backlog); unmapped on purpose |
| `/du payall` | `.payall` | start and stop carry over |
| `/du plugins` | `.plugins` | |
| `/du quote` | `.quote` | |
| `/du reloadconfig` | — | the mod reloads its config file; the port keeps settings in profiles |
| `/du replaceblock` | `.replace-block` | |
| `/du restore-ghosts` | `.restore-ghosts` | |
| `/du set-hand` | `.set-hand` | client-side, the mod's SetHand |
| `/du clickslot` | `.clickslot` | the module's own command, the same three numbers |
| `/du toggle` | `.toggle` | |
| `/du wait` | `.wait` | |

Bare `/du` opens the meteor menu (the mod's ClickGUI answer). The rewrite runs before the
dispatcher, in `Commands.dupersRewrite`; the client's chat gate calls it (MeteorGameViews.chatSend).

## The mod's keybinds

The mod's keybinds all ship unbound (GLFW_KEY_UNKNOWN), so the tutorials say "bind it". The
port's modules carry a toggle key setting each, and the ops that were keybinds are commands:

| The mod's keybind | Here |
| --- | --- |
| Click GUI (K) | Dupers - Click GUI (Controls), opens the meteor menu |
| Ghost Blocks | `.ghost` |
| Revert Ghost Block | `.restore-ghosts` |
| SaveGui | `.savegui` |
| RestoreGui | `.restoregui` |
| RestoreDialog | `.restoregui` (the saved container comes back) |
| PacketPause | `.delaypackets on|off`, with `All packets` turned on |
| JoinServerInvite | — | the invite flow lives on the mod's servers' side; unmapped |
