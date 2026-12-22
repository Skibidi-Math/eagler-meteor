# Port status: Meteor modules -> the port

One line per module. **FULL** = behavior ported through the current facade; **PARTIAL** = ported
with named gaps (each note cites the PATCHES.md hook it waits on). Every module compiles and
registers; none throw when their hooks are missing. Meteor's module set is mirrored 1:1 in scope:
every module exists, fidelity deepens as adapter hooks land. Generated from the module sources by
`scripts/gen_port_status.py` — regenerate with `python3 scripts/gen_port_status.py` after edits.


## Combat (30)

- FULL: 
  triggerbot(TriggerBot), aimassist(AimAssist), autototem(AutoTotem), autoweapon(AutoWeapon),
  autoexp(AutoEXP)
- PARTIAL:
  - killaura: the entity-type whitelist becomes group toggles, Timing's Smart mode is not ported yet (the cooldown drives attacks), and the shield-mode behaviours.
  - velocity: the fisherman toggle can't read the motion packet's target id through the facade yet (docs/meteor/PATCHES.md, P-42), so while it's on every.
  - criticals: Packet mode sends a move packet with a faked on-ground status right before the hit; the port's facade can't construct that packet yet.
  - bowaimbot: the entity-type whitelist and sort-priority matrix become group toggles and nearest-first; charge-aware crossbow timing lands with the pre-attack.
  - bowspam: the facade exposes no item-use state - Meteor reads getTicksUsingItem and calls releaseUsingItem (docs/meteor/PATCHES.md, P-28) - so the charge.
  - autolog: Meteor's smart mode predicts the damage of an incoming explosion or fall from packets; the port adds that with the damage-prediction hooks.
  - autosurround: the block list is a fixed obsidian family (no list settings), centering is not ported (needs a move-packet hook, P-26), the render group and.
  - autocity: the mining itself needs the block-attack packet hook (docs/meteor/PATCHES.md, P-27): the facade has no start/stop-destroy action, so the module stops.
  - autotrap: the block list is the fixed obsidian family, no render overlay, and the box-intersection check is a distance approximation since the facade has no.
  - selftrap: the block whitelist is the fixed obsidian family (no list settings), the render overlay is dropped, and centering snaps your motion toward the block.
  - selfweb: Meteor clicks the web straight into your own hitbox cell without a support block (its BlockUtils places via the packet path); the port needs a solid.
  - holefiller: the block list is fixed (no list settings), the force-fill keybind is dropped, the render overlay is dropped, and blast resistance is approximated.
  - burrow: instant mode's rubber-band - four fabricated move packets above your position plus a teleport - needs the packet-place/position hook (docs/meteor/.
  - antianvil: Meteor's scan is bounded by the game's interaction range and the port uses a setting instead; the anvil spawn can't be intercepted either .
  - antibed: the "break the bed that did appear above your head" step needs the block-attack packet hook (docs/meteor/PATCHES.md, P-27) and is guarded off.
  - antianchor: Meteor asks the item stack whether it's a slab block; the port matches hotbar ids ending in _slab, which covers vanilla slabs.
  - aura-bed: pause-on-eat and pause-on-drink need the item-use state (hook P-28, Meteor's `PlayerUtils.shouldPause` on `isUsingItem`) and are inert until then.
  - crystalaura: damage ignores the target's armor and blast protection (the entity armor read is docs/meteor/PATCHES.md, P-25), so rankings are raw-damage.
  - anchoraura: the facade cannot read the anchor's charge count (hook P-29, Meteor reads the `RESPAWN_ANCHOR_CHARGES` property), so the module tracks charged.
  - autoanvil: toggle-on-break (stop when the target's helmet slot empties) needs the entity armor read (docs/meteor/PATCHES.md, P-25) and is off; the anvil screen.
  - quiver: the facade has no use-item state, so the draw is paced by the module's own tick count and the release is the tick the module stops pressing (hook.
  - arrowdodge: the projectile simulator is a simpler step model, so trajectories differ by a block or two on long shots; ignore-own can't work because projectile.
  - attributeswap: whether a target is actively blocking, their effects, attributes and fall state are not exposed (hook P-17), so only the shield-breaker check.
  - autoarmor: armor points and toughness live in the item's attribute modifiers, which the slot view does not expose (hook P-31's data-component access), so.
  - autoweb: no render overlay, target priority is nearest-only, and the owner/vehicle checks Meteor layers on top are dropped.
  - offhand: the explosion half of Meteor's damage prediction reads incoming explosion packets (docs/meteor/PATCHES.md, P-25), so only falls are predicted, from the fall distance; the elytra toggle waits on the gliding flag read (P-17); and Meteor asks AutoTotem whether it locked the offhand before a swap, which the port's no-cross-module rule can't reach.
  - selfanvil: the anvil is clicked against a solid neighbour, since the packet-place path (docs/meteor/PATCHES.md, P-26) isn't taken; and Meteor's cancel of the anvil screen needs a screen-open event the framework doesn't fire yet.

## Movement (28)

- FULL: 
  autojump(AutoJump), entitycontrol(EntityControl), parkour(Parkour)
- PARTIAL:
  - airjump: Freecam integration (no jumps while spectating through the free camera) isn't ported - the port has no cross-module checks for it.
  - anchor: the hole scan checks block ids through the facade (the same bedrock, obsidian and crying obsidian set), so partial shapes count as solid; and.
  - antivoid: Meteor's Flight mode toggles its own Flight module on and off; the port has no cross-module access, so Flight mode hovers in place instead (zeroing.
  - autowalk: Meteor holds the direction keys down; the framework's movement input has no key setters yet (PATCHES, P-14), so the port steers velocity instead .
  - autowasp: starting the glide needs the elytra-start command packet, which the facade can't construct (no listed hook covers command packets) - the port jumps.
  - blink: 1, and they are the reason this module is partial: the hold-and-release half depends on the adapter re-sending the raw packet objects it handed.
  - clicktp: 1, and it is the module's core: the teleport packets can't be constructed through the facade yet (PATCHES, P-09, packet construction).
  - elytraboost: Meteor spawns a real firework rocket entity that carries you the way vanilla does; the port can't spawn entities (PATCHES, P-18), so the push is.
  - fastclimb: Timer mode speeds the whole game up while climbing and needs the tick-rate hook (PATCHES, P-13); the setting is there and does nothing until.
  - flight: Meteor's Abilities mode flips the player's fly ability flags, which the facade can't touch (PATCHES, P-17) - choosing it runs the Velocity behaviour.
  - guimove: Meteor passes your live key presses through while the screen is open; the framework has no key setters or key events yet (PATCHES, P-14), so the port.
  - highjump: Meteor multiplies the jump the moment the engine builds it, so it also covers jumps made while riding or by status effects; the port sees only.
  - jesus: Meteor makes the liquid blocks solid through collision-shape hooks (PATCHES, P-16) and spoofs the on-ground status for NCP (P-09) - the port floats.
  - longjump: Glide mode's per-tick motion tables ride on engine internals the facade doesn't mirror, so it isn't shipped (Vanilla and Burst cover the module's.
  - nofall: Packet and NoGround modes rewrite the on-ground flag inside the move packets, which needs packet construction (PATCHES, P-09); until the hook lands.
  - noslow: the rest of the module lives in engine hooks the facade doesn't reach - using an item (no using-flag on the player, P-17), cobwebs and berry bushes.
  - reversestep: the vehicle half (snapping vehicles down too) needs the vehicle move hooks (PATCHES, P-15); the ground search samples your centre column and the four.
  - safewalk: Meteor clips the movement inside the engine's collision sweep itself (PATCHES, P-16); the port clips the step in the MOVE event instead - per axis.
  - scaffold: the block whitelist becomes the built-in block list (no list settings yet), air place, radius, ahead-of-edge scanning, multi-block placement and.
  - slippy: Meteor overrides the block's friction constant inside the engine, per block, with a whitelist or blacklist (PATCHES, P-16, the movement-shape hooks).
  - sneak: Packet mode sends the sneak command packets without crouching your client, which needs packet construction (PATCHES, P-09) - choosing it runs.
  - spider: Meteor reads the engine's horizontal-collision flag directly (PATCHES, P-17); the port infers contact from block reads, so grazing a wall at a very.
  - sprint: keep-sprint and unsprint-on-hit send sprint command packets around attacks, which needs the pre-attack hook and packet construction (PATCHES, P-08.
  - step: Meteor raises the engine's step-height attribute, which makes the step truly instant and silent (PATCHES, P-16, the movement-shape hooks); the port's.
  - tridentboost: Meteor multiplies the riptide at the engine's velocity event with the real riptide flag; the port detects the launch by its velocity spike (PATCHES.

## Render (28)

- PARTIAL:
  - esp: the entity-type list becomes group toggles, the shader/glow and 2D modes need render-pipeline hooks the facade doesn't offer, and the canvas takes.
  - tracers: the entity-type list becomes group toggles, the offscreen indicator style needs a screen-space pass over projections (the facade's overlay event.
  - nametags: the entity-type list becomes group toggles; other players' ping, gamemode and armor rows need a wider entity view than the facade gives (only.
  - chams: the rendering. Meteor's chams run in the render pipeline — a depth-ignoring pass that draws the chosen entities through walls in a flat color, model.
  - xray: Meteor hides every other block by giving the client's section meshes an opacity and forces ores fully lit (its level-extractor mixin); the facade.
  - storageesp: the storage-block list becomes the fixed families above with group toggles, the shader mode needs the render pipeline (boxes only), hide-opened needs.
  - holeesp: Meteor only counts walls that blasts can't break (blast resistance 600 and up, with the unbreakable ones bedrock) and draws flat top/bottom quads.
  - cityesp: Meteor's sort-priority choice (lowest distance versus lowest health) is folded into nearest-first, since the port's target lists are already ordered.
  - tunnelesp: Meteor searches whole chunks on background threads with per-chunk caches and joins neighbouring cells into one box; the port scans a radius around.
  - voidesp: the world's lowest y isn't in the facade, so the port takes the vanilla floor heights (y -64 in the overworld, y 0 in the Nether and the End); worlds.
  - trajectories: Meteor's simulator also handles crossbows with multishot, charge-dependent bow speed and entity hits; the port simulates the one held item at full.
  - breadcrumbs: none beyond the adapter taking WorldCanvas.line; the segments draw as straight lines between section ends, exactly as Meteor's line mesh does.
  - trail: Meteor spawns the client's real particles (mc.level.addParticle) of the types you pick, behind the player, not a projectile; the facade has no.
  - breakindicators: Meteor shrinks the box to the block's collision shape as the break goes on and reads the destruction progress of other players' breaks from.
  - lightoverlay: this is the light-level read. Meteor's spawn check asks the world for each block's and sky's light at the spot (its BlockUtils.isValidMobSpawn).
  - logoutspots: Meteor keys spots by UUID from the tab list and draws the player's name and health over the box; the facade gives names only through the entities.
  - itemhighlight: the highlight itself. Meteor tints each matching slot from its container-screen mixin the moment the GUI draws; the facade has no slot or container.
  - handview: Meteor moves, rotates and scales each hand in full (vector3d position, rotation and scale per hand), follows the rotations manager's server-side.
  - entityowner: the whole point. Meteor reads the owner reference off tameable animals and ender pearls, resolves it through the tab list, and falls back to Mojang's.
  - bettertab: everything but the settings. Meteor rewrites each tab-list entry's display name through its tab-overlay mixin, asks the friend system per entry.
  - bettertooltips: nearly everything else. Meteor previews maps, books, banners, entities in buckets and bundles with its own tooltip renderers, adds food and status.
  - bossstack: everything but the settings. Meteor intercepts the game's boss-bar rendering in three places — the iterator that picks which bars draw, the text.
  - timechanger: Meteor's rewrite also stops every client-side system that reads the time (spawn checks, sky color transitions, the debug readout).
  - cameratweaks: the module's substance. Meteor moves the third-person camera farther out than the game allows, lets it clip through blocks instead of pulling in.
  - blur: the blur itself. Meteor takes the frame after the world renders, runs its own blur pipeline over it and draws it behind the open screen; the facade.
  - itemphysics: the physics. Meteor cancels the item entity's flat billboard draw and re-renders each item's model standing on its edge, lowered, rotated at random.
  - popchams: Meteor renders the player's whole model as a wireframe ghost (its fake-player renderer) and keys ghosts by UUID from the raw entity-event packet.
  - freecam: the camera never leaves the player's eyes.
  - wallhack: the ghosts draw over a radius around you at the chosen opacity, while Meteor gives the client's own section meshes the opacity and covers the render distance (docs/meteor/PATCHES.md, P-34); the occlude-chunks toggle rides the same meshes and waits with it.

Incari already ships upstream equivalents of FreeLook, Fullbright, NoRender, Zoom, Waypoints,
WeatherChanger, BlockSelection (as BlockOutline), Meteor's Keyboard HUD (as Keystrokes), its
Armor HUD (as Armor Potion View) and its Map HUD (closest stand-in: Minimap, which draws the
world around you rather than a held map) — the menu lists those instead.


## Player (31) + infrastructure (1)

- FULL: 
  expthrower(EXPThrower), fakeplayer(FakePlayer), fastuse(FastUse), multitask(Multitask),
  nameprotect(NameProtect), nominingtrace(NoMiningTrace), norotate(NoRotate),
  nostatuseffects(NoStatusEffects), portals(Portals), potionsaver(PotionSaver), reach(Reach),
  rotation(Rotation), speedmine(SpeedMine), commandhost(CommandHost)
- PARTIAL:
  - airplace: Meteor intercepts the use-item event itself and only acts for block-like items; the port can't intercept the game's use yet (docs/meteor/PATCHES.md.
  - antiafk: strafing left and right holds the movement keys themselves, which the port can't press yet (docs/meteor/PATCHES.md, P-17 input injection), so.
  - antihunger: the sprint-spoof cancels the start-sprinting command packet, but the port's packet event carries only the packet's type name, not its action field.
  - autoclicker: Meteor presses the game's mouse keys themselves, which also swings at blocks and uses items on blocks.
  - autoeat: the food's nutrition and saturation aren't readable through the facade yet, and whether the player is already eating needs the item-use hook.
  - autofish: 1 (docs/meteor/PATCHES.md, P-39 fishing hook state): the bobber's own FishHookState isn't on the facade, so the bite is read from its motion rather.
  - autogap: 1 (docs/meteor/PATCHES.md): the potion names come from the effect view's display names, which follow the client's language until the effect-id hook.
  - automend: the blacklist is one string of item ids separated by commas until the settings screen renders text lists; everything else works through the slot.
  - autoreplenish: the excluded-items list is one string of item ids separated by commas until text lists render; the facade's swap stands in for Meteor's inventory.
  - autorespawn: Meteor also records a death waypoint at the spot; the port's waypoint system isn't writable from modules yet, so only the respawn is done.
  - autotool: 1 (docs/meteor/PATCHES.md): the port can't ask the game how fast an item mines a block (P-31 item data), so the fit is a block-family and material.
  - breakdelay: 1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor writes the game's own block-break cooldown through its block-breaking-cooldown event.
  - chestswap: Meteor sends the container-close packet itself; the port asks the facade to close any open screen, which covers the common case and does nothing when.
  - ghosthand: 1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor replaces the game's whole use action from inside its item-use event, one interaction per.
  - instantrebreak: 1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor sends the game's own finish-breaking and punch packets, which restart the break server-side.
  - liquidinteract: 1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor lets the game's ray return liquid hits itself and routes the use event, both hands included.
  - middleclickextra: 1 (docs/meteor/PATCHES.md): Meteor holds the use key down and watches the item-use events to stop at the bow's full power; the port times the hold.
  - nointeract: 1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor cancels block and entity interaction through the game's own interact events, with hand.

## World (24)

- FULL: 
  autobrewer(AutoBrewer), autosign(AutoSign), autosmelter(AutoSmelter), buildheight(BuildHeight),
  collisions(Collisions), timer(Timer)
- PARTIAL:
  - ambience: the per-color tints (sky, cloud, grass, water, fog, lightning) need color-override hooks the facade doesn't take yet (Meteor's DimensionEffectsMixin.
  - autobreed: the entity list becomes the port's passive-animal filter (no per-type whitelist), the baby/adult filter needs entity age reads.
  - automount: the saddle check needs entity equipment reads (docs/meteor/PATCHES.md, P-17; Meteor asks Mob.isSaddled()), so the module mounts unsaddled animals.
  - autonametag: the entity-type whitelist becomes the living-non-player filter, and the renametag toggle can't tell a nametagged entity from a plain one, which needs.
  - autoshearer: the sheared/baby check needs sheep state reads (docs/meteor/PATCHES.md, P-17; Meteor asks Sheep.isSheared() and isBaby()), so the module shears.
  - echestfarmer: the breaking half. Meteor breaks the chest right back with a silk-touch pickaxe, which is where the obsidian comes from; the port can place and mark.
  - endermanlook: the angered check needs entity state reads (docs/meteor/PATCHES.md, P-17; Meteor asks Enderman.isCreepy()), so stun mode treats every enderman as.
  - excavator: Meteor hands the selection to Baritone, which digs with the game's full break sequence.
  - flamethrower: the put-out-fire rescue attacks the animal to end the burn (Meteor hits it the same way); the entity group list becomes toggles; the exact baby.
  - highwaybuilder: Meteor hands the work to Baritone, which digs the whole profile with the game's break sequence; the port marks the dig targets and turns, but.
  - infinityminer: Meteor drives Baritone to path and mine.
  - liquidfiller: the fluid state read stops at isLiquid(), so flowing liquid counts as a source and gets filled too (harmless in vanilla, one extra block spent).
  - noghostblocks: the place side. There's no place-block event in the port yet, so optimistic placements can still leave ghosts until the hook lands (docs/meteor/.
  - nuker: the mining half. Meteor sends the destroy sequence itself (legit or packet mode) and zeroes the game's breaking cooldown; the port marks targets.
  - packetmine: the break-speed math. The module sends Meteor's destroy sequence (start+stop per target, abort spam, the silent carried-item switch) over the game's own packet; progress is counted at bare-hand speed because the item's destroy-speed attributes need P-31's data-component read, and the game's own mining can't be cancelled (no StartBreakingBlockEvent hook yet).
  - spawnproofer: the light level. Meteor reads the block's sky and block light and skips anything already bright enough; the port has no light read, so it proofings.
  - stashfinder: persistence (Meteor saves the stash list to a JSON file; the port keeps it in memory for the session, the browser's storage writes are.
  - veinminer: the trigger and the mining. Meteor starts the vein from the real StartBreakingBlock event and mines each block through the game's break sequence.

## Misc (15)

- FULL: 
  autoreconnect(AutoReconnect), betterbeacons(BetterBeacons),
  bookbot(BookBot), discordpresence(DiscordPresence), notebot(Notebot),
  packetcanceller(PacketCanceller), serverspoof(ServerSpoof), soundblocker(SoundBlocker), spam(Spam)
- PARTIAL:
  - antipacketkick: everything except the settings. Meteor's four mechanisms (the decode-exception swallow, the compression-limit lift, the unlimited-NBT read, the bundle-limit lift) live in mixins over the connection (P-46); the port's events only see packets that decoded fine.
  - betterchat: fancy chat (small-caps glyphs need a glyph rewrite in the chat renderer, not just a string swap), player heads and hover/click events (the chat line.
  - inventorytweaks: container screens (steal/dump, chest sorting) need the container hook (P-27); xcarry, anti-drop and auto-drop are click/scroll interceptors.
  - messageaura: the greeting lands on the next tick after arrival rather than the arrival instant, and the ignore-friends toggle reads the port's friend system.
  - notifier: pearl tracking and the packet-driven totem pops of other players (the entity-event packet isn't decoded, docs/meteor/PATCHES.md P-42); the sounds.
  - packetlogger: file logging (the browser's file storage belongs to the framework's config layer, not modules); the chat lines, counts and sorted disable summary match Meteor.

## HUD (12)

- FULL: 
  activemodules(ActiveModules), combathud(CombatHUD), compasshud(CompassHUD), holehud(HoleHUD),
  itemhud(ItemHUD), lagnotifier(LagNotifier), moduleinfos(ModuleInfos), playerradar(PlayerRadar),
  potiontimers(PotionTimers), texthud(TextHud)
- PARTIAL:
  - inventoryhud: durability bars and enchantment glints would need per-slot item views (SlotView carries durability as numbers but the canvas draws the game's own.
  - playermodel: the real element needs the game's player preview on the HUD canvas (Meteor's PlayerModelHud drives its renderer directly; the port's canvas grows.

## Counts

| Family | Shipped | FULL | PARTIAL |
| --- | --- | --- | --- |
| Combat | 32 | 5 | 27 |
| Movement | 28 | 3 | 25 |
| Render | 29 | 0 | 29 |
| Player | 32 | 14 | 18 |
| World | 24 | 6 | 18 |
| Misc | 15 | 9 | 6 |
| HUD | 12 | 10 | 2 |
| **Total** | **172** | **48** | **124** |

Update this file whenever an adapter hook lands (the waiting modules are listed in PATCHES.md)
or when a module's fidelity changes: rerun `python3 scripts/gen_port_status.py`.

## The parity backlog's next ten (2026-12 review against meteor-client master)

Ranked by how much of a Meteor session each unlocks. Hooks cite PATCHES.md.

1. PacketMine's mining control (P-41): the port sends the destroy pair through the game's
   prediction with its own break-delta math, but can't cancel the game's own swing, and the
   item's real attribute speeds (efficiency, haste) are still tier-table approximations.
2. Packet field access so AntiHunger/NoFall/Criticals packet modes read and write (P-42, P-09).
3. The remaining commands of Meteor's 39 (the port ships 34: help, toggle, modules, bind,
   binds, friends, commands, settings, fov, gamemode, say, disconnect, rotation, waypoint,
   profiles, drop, reset, vclip, hclip, dismount, give, wasp, server, click, button, desync,
   savegui, restoregui, ghost, replace-block, restore-ghosts, kick, quote, wait - plus the
   PayAll module's payall, scan and plugins and Firewall's firewall, registered from their
   modules; `.binds` still lists raw key codes until the client's key names are exposed to the
   port).
4. The GUI: tabbed panels and Levenshtein search over titles+aliases like Meteor's.
5. Bundle packets: unwrap ClientboundBundlePacket in packetReceive, per sub-packet.
6. Friends persistence + online-name validation.
7. A configurable command prefix (Meteor's is a config value).
8. Chat suggestions while typing a command (Meteor's brigadier completions).
9. PacketLogger's file-logging group (framework config layer owns files).
10. Event priorities for the packet channels: the port's listeners run in registration order,
   so a canceller can't cut in front of the modules registered before it (Meteor registers the
   packet modules at HIGHEST+1).
