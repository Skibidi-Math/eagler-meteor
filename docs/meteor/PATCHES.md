# Patch spec: the adapter hooks the port needs

Every module ships code that compiles and degrades honestly where the client's adapter layer
(`:client` + its patches into the decompiled 26.3 tree) hasn't taken a hook yet. This file is the
work list: each hook says what it enables, which Meteor mixins it mirrors, and how the adapter
raises it into the framework's event channels or the `MeteorGame` facade.

The adapter follows Incari's own rules (`AGENTS.md`): patches are one- or two-line hooks wrapped
in `// Meteor start:` / `// Meteor end:` committed in `work/client`, then `./incari rebuild`
generates `patches/`. No decompiled code is ever committed.

## Status: the channels fire

The first adapter round is in; the hooks now number eleven (the packet tools round added the
exception-catch and suggestions hooks, the dupers round the sendCommand gate, the screen-key
round the KeyboardHandler keyPress hook). All eleven are baked into `patches/` (the meteor
commit, `patches/meteor/0228-fire-the-port-s-event-channels-chat-packets-move-knockback.patch`
and its successors through 0234). `incari.client.modules.MeteorGameViews` implements the facade
views (`ModuleGame` implements `MeteorGame`, so `meteor()` resolves), and fires the channels
from the vendor hooks. The `.meteor-hooks.yml` workflow re-bakes them whenever the installer or the adapter changes — it
runs `./incari setup`, installs with `scripts/meteor_hooks.py`, rebuilds, and lands the
regenerated `patches/` through its own pull request (main takes changes only through PRs):

| Hook (vendor file) | Fires | Notes |
| --- | --- | --- |
| `ClientPacketListener.sendChat` | `CHAT_SEND` | the gate takes the message over: commands first, then the listeners, then the resend (a prefixed message never sends) |
| `ChatListener.handleSystemMessage` | `CHAT_RECEIVE` | system messages |
| `Connection.send(Packet, listener)` | `PACKET_SEND` | the two-arg funnel, Meteor's mixin target |
| `Connection` genericsFtw handoff | `PACKET_RECEIVE` | beside Incari's ADR 0033 hook |
| `LivingEntity.travel` | `MOVE` | all entities pass; the adapter filters to the local player |
| `ClientPacketListener.handleSetEntityMotion` | `KNOCKBACK` | motion-packet pushes only; explosions still bypass (P-next) |
| `MultiPlayerGameMode.continueDestroyBlock` | `BLOCK_BREAK` | the continue-destroy path only; the start/finish paths stay in P-19/P-41 |
| `ClientPacketListener.handleCommandSuggestions` | `SUGGESTIONS` | the answer to a completion request, by its id; the TabScan, the pay-all queue and the plugin scanner read it (the packet tools round) |
| `ClientPacketListener.sendCommand` | the `/du` gate | the dupers tutorials' slash commands run client-side: bare `/du` opens the meteor menu, `/du <sub>` dispatches as its port command, everything else resends (the dupers round) |
| `Connection.exceptionCaught` | the decoder exception catch | AntiPacketKick's `ConnectionMixin.exceptionCaught` half, live since the packet tools round (patch 0231) |
| `KeyboardHandler.keyPress` | the container screen-key passthrough | module toggle keys fire while a container screen is open; the installer adapts to the decompiled keyPress form it finds (the screen-key round, patch 0234) |

## Event channels already added to the framework

| Channel | Payload | Adapter hook |
| --- | --- | --- |
| `Events.PACKET_SEND` / `PACKET_RECEIVE` | `PacketEvent` (typeName, raw, cancel) | one hook in the connection's send/receive paths (`ConnectionMixin`, `ClientPacketListenerMixin`) |
| `Events.MOVE` | `PlayerMove` (step velocity, cancel) | one hook before the player's physics step applies (`LocalPlayerMixin.tick`) |
| `Events.KNOCKBACK` | `Knockback` (push delta, cancel) | hook where `ClientboundSetEntityMotionPacket` and explosions apply to the local player (`ClientPacketListenerMixin.handleSetEntityMotion`, `handleExplode`) |
| `Events.CHAT_SEND` / `CHAT_RECEIVE` | `ChatEvent` (message, setMessage, cancel) | hooks in `ClientPacketListener.sendChat` and `ChatListener.handleSystemMessage` |
| `Events.BLOCK_BREAK` | `BlockBreak` (pos, blockName, progress, cancel) | hook in `MultiPlayerGameMode.continueDestroyBlock` / `startPrediction` |
| `Events.SUGGESTIONS` | `SuggestionsEvent` (request id, suggested names) | one hook in `ClientPacketListener.handleCommandSuggestions` (the packet tools round) |

Facade methods the adapter implements behind these hooks: `SelfView` (position/motion/inventory/
attack/use/useBlock/raycast/respawn/ping/name), `WorldView` (block reads, raycast), `EntityView`
snapshots from the client entity list, `MeteorGame.sendPacket/sendChat/disconnect/tickDelta`.
The packet tools round added the fabrications: `sendCommandSuggestion` (TabScan), `sendClickSlot`
and `sendButtonClick` (ClickSlot, `.click`, `.button`, through the game's own click path),
`desyncScreen`, `saveGui`/`restoreGui` (the close-without-packet trick and its undo), the ghost
ops (`ghostDelete`, `ghostReplace`, `ghostRestore`, client-side `setBlock` over the crosshair),
and `sendInvalidPosition` (the kick command's position form). The dupers round added
`SelfView.name` (the session name, Name Changer), `MeteorGame.setHandItem` (the set-hand
command's client-side stack), `MeteorGame.heldItemData` (the nbt command's one-line read) and
`MeteorGame.refreshTerrain` (No Texture Rotations' mesh rebuild).

## The hook backlog (P-xx)

| Hook | What it enables (modules waiting on it) | Meteor mixins mirrored |
| --- | --- | --- |
| P-08 | Pre-attack intercept: swap weapons before the swing, keep-sprint on hit (AutoWeapon swap-before-hit, KillAura shield modes, Sprint strict mode) | `MultiPlayerGameModeMixin.attack` |
| P-09 | Move-packet construction/rewrite, on-ground status spoof (NoFall spoof, ClickTP, Criticals Packet mode, AntiHunger, Flight anti-kick, Sneak packet modes) | `ServerboundMovePlayerPacketAccessor`, `ServerboundMovePlayerPacketMixin` |
| P-12 | Adapter-side packet buffer + resend (Blink release) | `ClientPacketListenerMixin` queue |
| P-13 | Client tick-rate override (Timer, FastClimb timer modes, LongJump glide) | `RenderTickCounterDynamicMixin`, `MinecraftMixin` |
| P-14 | Movement-key setters (AutoWalk smart, GUIMove passthrough) | `KeyMappingAccessor.setDown` |
| P-15 | Vehicle move event + vehicle packet read/write (EntityControl, ReverseStep on vehicles) | `AbstractBoatMixin`, `ServerboundMoveVehiclePacketAccessor` |
| P-16 | Collision/liquid shapes, step height, friction, ledge clipping (SafeWalk clip, Step attribute, Jesus fluid solidity, Slippy per-block, NoSlow blocks, NoFall anti-bounce, Collisions) | `BlockCollisionsMixin`, `EntityFluidInteractionMixin`, `PowderSnowBlockMixin`, `SlimeBlockMixin`, `ClipContextMixin` |
| P-17 | Input injection + player flag reads (AutoClicker mouse, AntiAFK strafes, MiddleClickExtra; horizontalCollision, gliding, riptide, using-item, fly ability, burning) | `MouseHandlerMixin`, `KeyboardInputMixin`, `LivingEntityAccessor` |
| P-18 | Client-side entity spawn (FakePlayer dummy, ElytraBoost rocket visual) | `FireworkRocketEntityMixin`, Meteor's FakePlayerEntity |
| P-19 | Block breaking control: start/stop/continue destroy (Nuker, Excavator, VeinMiner, EChestFarmer, InfinityMiner, HighwayBuilder, PacketMine, AutoCity, AntiBed breaks) | `MultiPlayerGameModeAccessor.startPrediction`, `ServerboundPlayerActionPacket` |
| P-20 | Collision shape editing API (Collisions) | Meteor's CollisionShapeEvent |
| P-21 | Sign-edit screen hook (AutoSign writing) | `AbstractSignEditScreenAccessor` |
| P-22 | Reconnect/join flow (AutoReconnect) | `ConnectScreenMixin`, `JoinMultiplayerScreenMixin` |
| P-23 | Sound event interception (SoundBlocker) | `SoundEngineMixin` |
| P-24 | Connection brand/handshake spoof (ServerSpoof) | `ClientIntentionPacket` handling |
| P-25 | Entity armor/toughness/blast-protection read (armor-aware damage ranking in CrystalAura/BedAura/AnchorAura/AutoAnvil) | `LivingEntityAccessor` armor fields |
| P-26 | Fabricated move packets + packet-place sequences (Burrow rubberband, SelfWeb/AntiAnvil adjacent-support placement, ArrowDodge dodges) | Meteor's `BlockUtils.packetPlace`, `ServerboundMovePlayerPacket.Pos` |
| P-27 | Block-attack/mining packets + container slot access (AutoCity mining, AntiBed break, AutoBrewer/AutoSmelter/BookBot/Notebot container control) | `MultiPlayerGameModeMixin.startPrediction`, screen accessors |
| P-28 | Item-use state read (ticks using, release) (BowSpam, Quiver, AutoEat finish, AutoGap, AutoFish charge) | `LivingEntityAccessor.getTicksUsingItem`, `TridentItemAccessor` |
| P-29 | Block explosion-resistance + state properties (HoleESP classification, anchor charge read) | `AbstractBlockStateMixin` |
| P-30 | Projectile owner read + typed spawn cancel (ArrowDodge) | `ProjectileUtilMixin`, `ClientboundSpawnEntityPacket` |
| P-31 | Item data components (potion contents, charged crossbow) | `ItemContainerContentsMixin`, `CrossbowItemAccessor` |
| P-32 | `WorldCanvas.line` implementation in `render-webgl2` (Tracers, Trajectories, Breadcrumbs, Trail, StorageESP lines) | Meteor's own render system (drawn in-engine) |
| P-33 | Block/sky light read (LightOverlay, SpawnProofer) | Meteor's `BlockUtils.isValidMobSpawn` path |
| P-34 | Section-mesher transparency (Xray see-through) | Meteor's chunk-render/level-extractor mixins |
| P-35 | Camera position offset (Freecam position detach; angles already work via `Events.CAMERA`) | Meteor's freecam camera-entity mixin |
| P-36 | World-space text (Nametags full fidelity, EntityOwner labels, LogoutSpots tags) | Meteor's NametagRenderer |
| P-37 | Item render pass (ItemPhysics, HandView poses) | `ItemRendererMixin`, `ItemTransformMixin` |
| P-38 | Entity render pipeline (Chams, ESP glow modes) | `LivingEntityRendererMixin`, `RenderLayerAccessor` |
| P-39 | Fishing bobber state (AutoFish real catch detection) | `FishingHookMixin`, `FishingHookAccessor` |
| P-40 | Interaction range override (Reach) | `AttackRangeMixin`, `GameRendererMixin.pick` |
| P-41 | Shared mining/item-use control: break-cooldown write, start/finish break, use interception, crosshair trace filter, attack-while-use, item-use cooldown, mining progress/haste (BreakDelay, InstantRebreak, GhostHand, LiquidInteract, AirPlace, NoInteract, Multitask, FastUse, SpeedMine; the destroy half of Nuker-class modules) | `MultiPlayerGameModeMixin` family |
| P-42 | Packet field read/write (AntiHunger sprint flag, SpeedMine Grim bypass, MiddleClickExtra quick swap) | packet accessors |
| P-43 | Status effect read/write incl. ids (NoStatusEffects, PotionSaver, SpeedMine haste) | `MobEffectInstanceMixin`, `MobEffectInstanceAccessor` |
| P-44 | Session username + skin layer control (NameProtect) | `AbstractClientPlayerAccessor` skin/session |
| P-45 | Portal screen handling (Portals) | `LocalPlayerMixin` portal ticks |
| P-46 | Compression/bundle limits (AntiPacketKick's oversized-packet half) | `CompressionDecoderMixin` (the `ConnectionMixin.exceptionCaught` half is live: the exception-catch hook) |
| P-47 | Player-info reads: ping, armor rows (Nametags rows, LogoutSpots tags) | `PlayerInfoMixin`, `PlayerTabOverlayMixin` |
| P-48 | Place-block event (NoGhostBlocks' placing half) | Meteor's PlaceBlockEvent path |

## Sequencing

1. **P-08, P-09, P-19, P-32, P-41** first: they unblock the flagship behaviors (KillAura
   weapon-before-hit, NoFall/Criticals spoof classes, all block-destroy modules, every line-drawing
   render module, mining control).
2. Then the movement/physics family: P-15, P-16, P-17, P-13.
3. Then the render/GUI long tail: P-33 to P-38, P-47.
4. The rest follow the modules that need them.

Each hook is one or two patch lines in `work/client` plus adapter code in `:client` that raises
the framework channel or fills the facade view — the same shape as Incari's existing hooks
(`Events.ATTACK`, `Events.TURN`, `predictBreaks`, `overrideSky` are the templates to copy).
