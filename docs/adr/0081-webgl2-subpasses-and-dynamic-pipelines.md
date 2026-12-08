# ADR 0081: WebGL2 draws 26.4's subpasses one framebuffer at a time

- Status: proposed (desktop builds and tests only; not yet run in a browser)
- Date: 2026-11-21
- Builds on: ADR 0007 (shaders translated at build time), ADR 0012 (WebGL2 backend)

## Context

26.4 (from snapshot 10) changes three things the WebGL2 backend relies on:

- **Render passes have subpasses.** A pass takes a `RenderPassLayout`: attachments, and subpasses
  that each draw into some of them and read others as input attachments (`subpassInput`).
  Improved transparency is one pass of five subpasses.
- **Shaders reach the device as SPIR-V.** `PipelineBuilder` compiles GLSL with shaderc (native)
  and hands the device SPIR-V and its reflection. The browser has neither.
- **Most pipelines are made on demand.** `RenderPipelines.terrain(..)`, `entity(..)` and the other
  factories build a pipeline from a record of variant, flags and OIT stage. The static fields the
  build's shader catalog read are mostly gone.

WebGL2 has no subpasses, no input attachments and no framebuffer fetch.

## Decision

| Part | How |
| --- | --- |
| Subpasses | Each subpass binds a framebuffer of its own color and depth attachments, as the game's OpenGL backend does. `nextSubpass` switches framebuffers |
| Input attachments | SPIRV-Cross already writes `subpassLoad` as `texelFetch(.., ivec2(gl_FragCoord.xy), 0)` on a `sampler2D` outside Vulkan. The backend binds the attachment's texture with a nearest, one-level sampler. The layout never lets a subpass read what it draws into, so there's no feedback loop |
| Compiling | `PipelineBuilder` hands pipelines to the installed `PipelineCompilingBackend` (a patch hook). WebGL2 installs its device, so shaderc never loads. Uniform bindings come from the pipeline's bind groups, not from reflection |
| Input attachment indices | The shader tool reads each `input_attachment_index` from SPIR-V reflection into `shaders.json` (format 2). They don't follow the bind group order |
| Shader catalog | `PipelineCatalog` calls each public `RenderPipelines` factory with every combination of its record: enums, variants (`values()`), booleans and OIT stage (null too). Static pipelines and post effects are added as before |
| Texel buffers passed to functions | 26.4's terrain shader decodes faces in a function taking a `usamplerBuffer`. The texel-buffer rewrite also changes such parameters, and their `texelFetch` calls |

The headless device in `app-web` installs itself the same way.

## Consequences

- 403 pipelines, 412 distinct stages, 610 programs linked by glslang. `shaders.json` grows from
  43.5 kB to 55.6 kB gzipped (snapshot 10), mostly from terrain's variants (wireframe and
  multi-draw included).
- Improved transparency costs a framebuffer switch per subpass, where tiled GPUs keep a Vulkan
  subpass on chip. Chromebooks should keep it off; measure before changing that.
- Resource packs still can't change shaders in the browser (ADR 0007).
- Not yet checked in a browser: the terrain path (faces in a texel buffer, `TexelBufferTexture`)
  and OIT. `./gradlew :app-web:browserCheck` and `screenshotDiff` are the next step.
