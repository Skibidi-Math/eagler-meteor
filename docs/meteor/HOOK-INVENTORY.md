# Hook inventory: Meteor mixins -> the port's surfaces

Where every Meteor mixin's job lands in this port. "Channel" or "Facade" means the surface exists
today (framework event channel or `MeteorGame`/`SelfView`/`WorldView` method); "P-xx" means the
adapter hook listed in PATCHES.md is still to be written.

| Meteor mixin group | Port surface |
| --- | --- |
| `ConnectionMixin`, `ClientPacketListenerMixin` (send/receive), `PacketBundlingMixin` | `Events.PACKET_SEND` / `PACKET_RECEIVE` (live) |
| `ClientboundSetEntityMotionPacketAccessor`, `ClientboundExplodePacketMixin` | `Events.KNOCKBACK` (live) + Velocity/BowAimbot modules |
| `LocalPlayerMixin`, `PlayerMixin`, `EntityMixin`, `LivingEntityMixin` (tick/physics) | `Events.MOVE` (live), `SelfView` setters (live) |
| `KeyboardInputMixin`, `KeyboardHandlerMixin`, `MouseHandlerMixin` | `Events.MOVEMENT` / `Events.CLICK` / `Events.TURN` (live), key injection P-17 |
| `MultiPlayerGameModeMixin` (attack/use/destroy) | `SelfView.attack/useItem/useBlock` (live), mining control P-41, pre-attack P-08 |
| `ServerboundMovePlayerPacketMixin/Accessor` | `Rotations` manager (live), ground-status spoof P-09 |
| `CameraMixin`, `GameRendererMixin` (camera/FOV/pick) | `Events.CAMERA` + `overrideFov` (live), position offset P-35, pick filter P-41 |
| `LevelRendererMixin`, `EntityRenderDispatcherMixin`, `EntityRendererMixin`, `GuiRendererMixin` | `Events.WORLD` (`WorldCanvas`) + `Events.OVERLAY` (live), lines P-32, entity pipeline P-38 |
| `ItemRendererMixin`, `FirstPersonHandsAndItems*`, `ItemTransformMixin` | `Events.HELD_ITEM` (live), poses P-37 |
| `GuiMixin`, `HudMixin`, `BossHealthOverlayMixin`, `PlayerTabOverlayMixin` | HUD elements (live), tab/boss hooks noted in module READMEs |
| `ChatComponentMixin`, `ChatListenerMixin`, `ChatScreenMixin` | `Events.CHAT_RECEIVE` / `CHAT_SEND` (live) |
| `FishingHookMixin`, `FishingHookAccessor` | AutoFish timer half (live), state read P-39 |
| `BlockBehaviourMixin/Accessor`, `AbstractBlockStateMixin`, `BlockStateMixin`, `ClipContextMixin` | `WorldView.block` + `BlockStateView` (live), resistance P-29, clip P-16 |
| `LevelChunkMixin`, `ClientChunkCacheAccessor`, `LevelAccessor` | mesher-driven `BlockGhosts` (live), transparency P-34 |
| `SoundEngineMixin`, `MusicManagerMixin` | SoundBlocker P-23 |
| `MobEffectInstanceMixin/Accessor`, `FoodDataMixin` | PotionTimers HUD (live), effect writes P-43 |
| `AbstractContainerScreenMixin`, `SlotMixin`, `CreativeSlotMixin`, screen accessors | `SelfView.slot/swapSlots/dropSlot` (live), container screens P-27 |
| `AbstractSignEditScreenAccessor`, `BookEditScreenMixin`, `BookViewScreenMixin` | AutoSign P-21, BookBot P-27 |
| `ConnectScreenMixin`, `JoinMultiplayerScreenMixin`, `DisconnectedScreenMixin` | AutoReconnect P-22 |
| `CompressionDecoderMixin`, `AddressCheckMixin`, `FriendlyByteBufMixin` | AntiPacketKick's compression half P-46, ServerSpoof P-24 |
| `ArmorStandRendererMixin`, `EntityHitboxDebugRendererMixin` | Incari's Hitboxes feature (already shipped upstream) |
| `Baritone/indigo/lithium/metallum/sodium` integration mixins | out of scope for this port (Baritone is its own project) |

Meteor's module sources remain the behavior spec for every module: the port reads them at
`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/` and reimplements
through the surfaces above. No Meteor or decompiled code is copied (Incari's `copycheck` guards).
