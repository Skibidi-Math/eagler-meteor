# Porting notes: 26.4 (from 26.4-snapshot-10, now the 26.4 release)

The `dev/26.4` branch runs the tree against the `26.4` release (ported from `26.4-snapshot-10`
through the pre-releases and rc-1). This lists what 26.4 changed
and how each part was handled. Steps are in [`updating.md`](updating.md); this file is what that
guide can't know ahead.

Status on 26.4-pre-3: the vendor tree applies, every module compiles, `./gradlew check` passes,
the shaders translate (404 pipelines, all link) and `:app-desktop:smokeTest` passes all 16 checks
on OpenGL. On Vulkan (vanilla's default since 26.4) the same run lost the device on its first
presents (`VK_ERROR_DEVICE_LOST`, radv, Wayland) until `render/0227` (see "Vulkan device loss"). The browser build links on pre-3 (50,928 classes, 0 warnings) and `:app-web:browserCheck`
passes: the main loop runs at 42-60 frames a second in headless Chromium. On the GPU
(`-Pbrowser.gpu=gl`) a new singleplayer world opens with the server in its worker and plays: terrain,
sky, third person, chat commands, night, rain, the Nether, inventory, F3 and pause, at 60 fps.

## Before you start (step 1 of the guide)

| Look at | 26.4-snapshot-10 (pre-3: see above) |
| --- | --- |
| Java | still 25: TeaVM 0.16 can read it |
| Netty | 4.2.19, the version that broke web joins: keep the browser's own pin at 4.2.18 |
| New libraries | `oshi-core-ffm` 7.x and `oshi-common` replace `oshi-core` 6.x; authlib 12, DFU 11, lz4 1.12, JNA 5.19 |
| 26.3's own pin | Mojang's manifest now lists 26.3's JSON as `ead839…`, not the `9f67e1…` main pins: a fresh `fetch` on main fails |

## From rc-1 to the release

Mojang changed three classes: `SharedConstants` and `DetectedVersion` (a stable version, data
version 5136, and the release protocol 778 in place of the snapshot one) and `MultiPlayerGameMode`
(hitting a new block no longer resets the break delay; nothing in Incari uses it). Same Java (25)
and libraries. All 215 patches apply as they were, the replaced classes match their stamps,
`./gradlew check` passes and `:app-desktop:smokeTest` passes all 16 checks on OpenGL. ViaVersion
had no release with 26.4 then; 5.13.0 (2026-12) adds it, and Incari now pins it. The browser build, `smokeReplay` and the Rust build weren't re-run on the release.

## From pre-3 to rc-1

All 215 patches apply as they were, every replaced class matches its stamp, the libraries are the
same (Java 25) and `./gradlew check` passes. `:app-desktop:smokeTest` passes all 16 checks on
OpenGL (`preferredGraphicsBackend:"opengl"` in `run/smoke-host/options.txt`; Vulkan still loses the
device). `smokeReplay` passes 25 of 26: after the jump back to 0.5 s the replay pauses at 0.84 s,
before the recording player's spawn, where 26.3 played on to ~1.9 s. The browser build links
(50,971 classes, 0 warnings, 33 minutes) and `:app-web:browserCheck` passes in headless Chromium
(49-60 frames a second). On the GPU (`-Pbrowser.gpu=gl`) a new world plays as on pre-3: walking, third
person, commands, night and rain, the Nether, inventory, F3 and pause, at 58-60 fps. `browser-checks/singleplayer.steps`
no longer reaches a world: its clicks are for the old title screen and the welcome screen's Continue
button (now at y 0.971).

## From snapshot-10 to pre-3

| What | Change |
| --- | --- |
| Patches | 199 of 201 applied as they were. `decompile/0004`'s `Block.setValueHelper` cast is now decompiled right. `online/0199` shrank to one condition: 26.4-pre-3 makes signaling an authlib 13 service that's already null in offline developer mode |
| Replaced classes | `audio.Listener` splits `setTransform` (keeps it) from `update()` (sends it), as vanilla now does; `ClipboardManager` only changed how vanilla hands SDL the text |
| Libraries | Mojang ships its own LWJGL build (`3.4.3-mojang`, the same classes as 3.4.3): Incari still compiles against Central's 3.4.3, and `check-mojang-pins.sh` reads `X-mojang` as `X`. Guava 33.8.0, Gson 2.15.0, authlib 13. Netty stays 4.2.19, Java 25 |
| Browser | Signaling moved to `com.mojang.authlib.services.signaling`: the survey rule that removes it follows |
| API | `SimpleSoundInstance.forUI(sound, pitch)` is gone (`forUI(sound)` or `(sound, pitch, volume)`); `MinecraftServer.createCommandSourceStack()` is nullable |

## Patches

202 patches: 195 applied (many by hand), 7 dropped because vanilla made them pointless:

| Patch | Why it went |
| --- | --- |
| `render/0017` Vulkan check at start-up | vanilla no longer checks in `Minecraft`'s constructor |
| `render/0019` Vulkan feature tables | vanilla loads them with the native libraries (desktop only) |
| `render/0052` terrain vertex format | terrain has no vertex buffer any more (see *Terrain*) |
| `world/0109` surface writes | `ChunkTerrainBuilder` writes sections directly already |
| `world/0110` biome cells | surface rules read the chunk's own per-block biomes, no blur |
| `worldgen/0119` surface buffers | surface density getters were rewritten |
| `decompile/0005` a dropped loop exit | 26.4's decompile keeps that loop's exit |

`SurfaceWrites`, `BiomeCells` and `SurfaceBuffers` were deleted with their switches.

Four patches are new, so there are 199: the `decompile:` fixes and the cursor hook below, and the
browser's `worldgen/0198` (monomorphizer) and `online/0199` (signaling). The budget grew to 2507
changed lines, mostly the 555-line decompile patch.

Two dropped decompile hunks compiled fine but ran wrong, so they were found by searching for
their pattern: `IntervalSelectFunction`'s loop exit (an endless loop in terrain generation) and
`BlockGetter`'s float-for-double constants. [`updating.md`](updating.md) now says to look.

New vendor commits: `decompile:` fixes for 26.4 (Vineflower 1.12 leaves raw `SwitchBootstraps`
type switches and record patterns in four classes: `GlCommandEncoder`, `VecDeltaCodec`,
`EnvironmentAttributeDebugRenderer`, `MonomorphicDelegateTemplate`), and
`platform: Show and hide the cursor through the platform` (26.4 hides the cursor while the menus
are steered by keyboard).

Replaced classes brought in line: `Window` (`show()`, `isWayland()`, borderless padding),
`SDLEventHandler` (`KeyEvent` repeat flag, no shift-scroll inversion, `onDrop` without handle),
`audio.Library` (`DebugFact`), `ServerAddress` (query properties, `id@host`, `createConnectionDetails`).

## API changes Incari's code met

| Area | 26.3 | 26.4 |
| --- | --- | --- |
| GUI | `extractRenderState(g, mouseX, mouseY, a)` | `extractRenderState(g)`; `g.mouseX()`, `g.mouseY()`, `g.partialTicks()`, `g.extractWithoutMouse(..)` |
| HUD | `extract*(g, deltaTracker)` | `extract*(g)`, plus `Hud.update(DeltaTracker)` |
| Widgets | `visible` field, `isHoveredOrFocused()` | `setVisible`/`isVisible`, `isHighlighted()`; `addRenderableOnly` gone |
| GUI pipelines | `RenderPipelines.GUI_TEXTURED` | `GuiPipeline.TEXTURED`; `GuiElementRenderState.pipeline()` returns `GuiPipeline` |
| Pipelines | static `RenderPipelines.*` | mostly made on demand: `RenderPipelines.entity(EntityParameters)`, `gui(..)`, `terrain(..)`; cached per parameters |
| Compiling | `getCompiledPipeline(p)` | `getCompiledPipeline(p, subpass)`; passes take a `RenderPassLayout` |
| Shaders | GLSL to backend | `PipelineBuilder` (now in `com.mojang.blaze3d.pipeline`) compiles GLSL to SPIR-V with shaderc; the device takes SPIR-V `CreateInfo` |
| Textures | `DynamicTexture`, `ReloadableTexture`, `SimpleTexture` | `TextureProvider` + `TextureResources`; Incari's `ImageTexture` stands in for `DynamicTexture` |
| Uploads | `writeToTexture(texture, image, ..)` | `image.writeToGpuTexture(encoder, texture, ..)` |
| Texture lifetime | textures closed after their views | `UiLightmap` closes its texture and keeps the view: a backend deletes a texture only once its views are closed |
| Quads | `QuadInstance.getColor(vertex)` | one color, per-vertex `getBrightness` |
| Biomes | 4x4x4 noise biomes, `BiomeManager` blur | per-block biomes in each section; new `NOISE_BIOMES` status; `level.getBiome(pos)` |
| Fluids | `WATER` and `FLOWING_WATER` | one fluid with a `SOURCE` property; `FluidState.isFalling()` |
| Worldgen | `buildTerrain(.., biomeManager, region, ..)` | `buildTerrain(chunk, blender, randomState, structures, region, possibleBiomes)`; possible biomes are the chunk's own |
| Networking | `initiateServerbound*(host, port, ..)` | `ServerConnectionDetails`; `ServerAddress` carries query properties into the handshake |
| Login | `ClientboundHelloPacket`, `Crypt` | gone: `util.crypto` session key exchange with rekeying |
| Services | `create(proxy, keys)` | authlib 12: `create(proxy, keys, gameVersion)` |
| Misc | `Mth.clamp`, `SharedConstants.IS_RUNNING_IN_IDE` | `Math.clamp`, `DevUtil.IS_RUNNING_IN_IDE` |
| Worldgen classes | none | `util.monomorphizer` makes classes at run time with `java.lang.classfile` (off in the browser) |

## Turned off on this branch

| What | Why | To turn back on |
| --- | --- | --- |
| Instanced particles under improved transparency | OIT stages are subpasses now | check copies against the OIT subpasses |

## Terrain

Sections are faces in a texel buffer (`BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT`); the vertex
shader pulls them by `gl_VertexID` (`PER_FACE_INCREMENT` defines), and multidraw uses a
`CHUNK_DATA_INSTANCED` instance buffer. `render-webgl2`'s `TexelBufferTexture` stands in for buffer
textures, which WebGL2 lacks.

Incari's mesher and draw lists are back on for this format:

| What | Change |
| --- | --- |
| Mesher | Writes 26.4's 32-byte faces and each layer's quad table (`incari.mesher.Faces`), model quads keyed by the tables' id. `smokeMesher` on pre-3: 17,889 sections, 0 differ |
| Draw lists | `TerrainDrawLists` builds 26.4's indirect draws from each section's kept draws, without objects per section (`DrawListBuilder`, checked by `DrawListBuilderTest`) |
| Arithmetic | 26.4's `Mth.sin`/`cos` round to the nearest table step, are odd/even, and have exact quarter turns; `GameMath` follows (`MeshTableExport.checkArithmetic` caught it) |
| Quad table | `SectionBufferBuilder` finds model quads by identity (`SectionQuadIndex`), not by hashing the whole quad; fluid quads keep the value hash |
| Pipelines | `ChunkSectionLayer.pipeline()` reads a table (`TerrainPipelines`), not a new key per layer per frame |
| Compact vertex | Gone (ADR 0023's `TerrainVertexFormat`, `CompactTerrainRewrite`): 26.4's faces replace it |

## World generation

26.4 dropped three of Incari's world generation changes (see *Patches*); these take their place
in the browser. Each is on in the page and the server worker, with `?<option>=game` for the game's
way, and `TerrainEquivalenceTest` checks the terrain is unchanged with all of them on.

| Option | What |
| --- | --- |
| `surfacebuffers` | The surface rules' prefilled ore vein volumes (2 a chunk, up to 16×16×height floats) reused per thread (`SurfaceBuffers`) |
| `biomescratch` | The biomes step's noise and jitter arrays (about 100 KB a chunk) reused per thread (`BiomeScratch`) |
| `carverbiomes` | Terrain helpers keep each chunk's carver biome (`CarverBiomes`), as the server keeps it per chunk; without, every job sampled 17×17 chunks' climate |
| `upscales` | `PolymorphicUpscaler.upscaleValue` without arrays, bit-exact (`Upscales`, `UpscalesTest`) |

Helper jobs carry only the centre chunk's biomes (`TerrainJob`). Measured and left as they are:
per-block biome palettes have 2.4% more bits than needed, 5.9% of packed bytes
(`BiomePalettesTest`), and `getFirstFreeHeight` can't stop early, since 26.4 samples the column as
one density volume. Building the monomorphizer's classes ahead of time wouldn't help: they gain only
from HotSpot folding an instance's fields.

## Browser

| Was blocking | Done |
| --- | --- |
| `render-webgl2` implemented the 26.3 backend | Ported: subpasses as framebuffers, input attachments as textures, viewport, stencil clears, the new copy and surface calls. The device installs itself as `PipelineCompilingBackend` (ADR 0081) |
| Shader translation read static `RenderPipelines` fields | `PipelineCatalog` calls every factory with every parameter combination: 403 pipelines, 412 stages, all link. `shaders.json` is format 2 (input attachment indices) |
| OIT is one pass of five subpasses | Drawn subpass by subpass, as the OpenGL backend does (ADR 0081) |
| The monomorphizer makes classes with `java.lang.classfile` | Survey rule deletes `java.lang.classfile`; `RuntimeClasses.disable()` in `WebMain` keeps the delegates as they are (patch `worldgen/0198`) |
| Session crypto (X25519, HKDF, HMAC) | `web-classlib` has them over Bouncy Castle (`KeyExchangeTest` against the JDK). The XDH `KeyFactory` is needed at start-up: `ByteBufCodecs` asks for it as it loads |
| Signaling retried Mojang for ever | Not made while Mojang's services are off (patch `online/0199`) |
| `app-web`'s headless device | Ported to the 26.4 device API, installs itself like WebGL2 |

The browser build links (50,876 classes, 0 warnings, 1,219 references removed) and
`:app-web:browserCheck` passes: the game reaches its main loop at 42-60 frames a second in headless
Chromium (SwiftShader). Getting there also took:

| Problem | Fix |
| --- | --- |
| TeaVM runs out of memory at 20 GB, in dependency analysis (about 100,000 types, a million type sets) | `-Pteavm.heap=24g` (new property); analysis takes about 25 minutes. `-Pteavm.verbose` now prints TeaVM's phases and heap, `-Pteavm.heapDump` dumps the heap on running out |
| Link errors: the monomorphizer's reflection, `Thread.ofPlatform` (signaling), `Files.readAttributes` (Windows-only check) | Survey rules; the signaling client isn't made at all without Mojang's services |
| `Stream.ofNullable` (`/attribute` suggestions) | `web-classlib` `StreamAdditions` |
| No world opened: the server worker's first chunk failed in the monomorphizer (a delayed crash, so later steps saw missing neighbours) | `RuntimeClasses.disable()` in `GameWorkerMain` too, not only on the page |
| `/` commands: the browser makes a new default requirement lambda per builder, so `CommandBox` didn't recognise it | `Lambdas.sameSite` compares the lambda's class (patch `commands/0202`) |
| Worker stack traces were unreadable | Workers get the page's stack deobfuscator |
| TeaVM's wasm generator crashed on `SamplerContext.sampleVolumeCached` | `isAvailable() ? beginZone(..) : null` with Tracy removed left an untyped null: `RemovalTransformer` now types a removed value as `Object` where it's only null-checked or the receiver of removed calls |

Performance work on WebGL2 for 26.4 (checked by unit tests, not yet on a GPU):

| What | Change |
| --- | --- |
| `DeviceLimits` | 26.4 reordered the record (direct multi-draw count, indirect count, texel elements). WebGL2 still passed 26.3's order, so terrain got 8 indirect sub-draws and 1 MB vertex heaps. `WebGl2Limits` and `HeadlessDevice` pass the right fields; tests check each one |
| Texel buffers | Writes update the texture as they happen (at most three `texSubImage2D`); nothing uploads at draw time. Terrain heaps keep no copy in wasm memory: their contents wait in a WebGL buffer until the first bind |
| Shaders | Programs start compiling when the game precompiles, are shared across subpasses, and are waited for at first draw (`KHR_parallel_shader_compile` finishes them between frames) |
| Passes | Clears go through the subpass framebuffer (`SubpassClears`); framebuffers are found without allocating. No `invalidateFramebuffer`: OIT's don't-store attachments are read by later subpasses |
| Terrain multi-draw | 26.4's section entry is 24 bytes and a `gl_DrawID` row held 16, so no terrain pipeline multi-drew: each section was its own call, with its instance attributes re-pointed. Rows are now 32 bytes (512 a batch) |
| Pipelines | `CompiledPipelines` remembers what `PipelineCache` handed out (no key made per draw); weather finds its pipeline once per OIT stage |

Smaller costs 26.4 added, now cut:

| What | Change |
| --- | --- |
| Server key pair | `SessionKeyExchange` makes its X25519 key pair on the first remote login, not at server start, so a singleplayer world never makes one |
| Mesher tables | Built on the title screen in slices (ADR 0032) instead of when the first world is created. Fluid covers are worked out once per face shape (135), not once per state (37,840) |
| Block sound sets | Each step, fall and hit sound looked its set up in the registries twice; `BlockSoundCache` keeps it per state and registry access |
| Unused packages | The survey's new `absent` rule leaves Realms world upload and the environment attribute debug screen out of the browser build. Friends, social, the monomorphizer, gametest and jsonrpc are still reached at run time (reasons in `tools/survey/README.md`) |

Still open:

1. **Measure the world:** `screenshotDiff` and the benchmark. Terrain draws (checked by eye on the
   GPU); OIT (translucent water, glass) hasn't been looked at closely.
2. **Browser check scripts:** `singleplayer.steps` and the others click 26.3's button positions.
3. **The heap:** decide whether 24 GB becomes the default, or find what 26.4 adds to the analysis.
4. **ViaVersion** 5.13.0 adds 26.4 and is pinned. `:app-desktop:smokeServer` passes every check
   on vanilla 1.8.9, 1.12.2 and 1.20.4 through `tools/wsbridge`; the browser hasn't been re-run.
5. **Eagler servers** run offline, so they never send 26.4's key exchange; nothing to change.

## Vulkan device loss

Fixed in `render/0227`. Mojang's `VulkanCommandEncoder.writeToTexture` staged each upload at 1-byte
alignment, but a buffer-to-image copy's offset must be a multiple of the texel size (and of 4).
Incari's title screen uploads font glyphs (R8, odd sizes) and UI atlas images (RGBA8) in the same
frame, so an atlas write started misaligned and RADV (RX 9060 XT, Mesa 26.3) hung the GPU: a whole
GPU reset, then `VK_ERROR_DEVICE_LOST` at present. Vanilla's title screen never mixes the two, so
it ran fine. Found with `RADV_DEBUG=hang` (the hung draw was `meta_blit2d` into the 512x512 atlas)
and a log of 512-wide writes. After the fix `:app-desktop:smokeTest` passes all 16 checks on Vulkan.

## Smaller follow-ups

- `platform-desktop`: 26.4 drops the `SDL_VIDEO_MINIMIZE_ON_FOCUS_LOSS` hint and treats macOS Caps
  Lock (scancode 57) specially.
- `GraphicsBackends.checkVulkanAvailable`, `isVulkanOffered` and `installVulkanCheck` are unused.
- Mojang's friends screens (`gui/screens/friends`) grew; check the browser never calls their service.
- ADR 0023, 0027 and 0041 describe parts that changed; write an ADR when 26.4 lands.
