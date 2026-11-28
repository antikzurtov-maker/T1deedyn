# CustomSky 2.0 — render audit (Minecraft 1.21.0)

Audited branch: `feature/custom-sky-entity-animations`
Audited revision: `a0a144f0b1cc182cfed2c4cd92f8f2a940979f49`

## Existing render path

1. `CustomSkyModule` owns the existing module toggle and three generic settings (mode, quality, intensity).
2. `ModConfig` persists the existing sky settings: enabled, mode, quality, intensity, brightness, saturation and one custom RGB color.
3. `ClientWorldSkyMixin` modifies vanilla return values for sky color, cloud color and star brightness.
4. `WorldRendererSkyMixin` injects at the tail of `WorldRenderer.renderSky(Matrix4f, Matrix4f, float, Camera, boolean, Runnable)`.
5. `CustomSkyGeometryRenderer` builds three static GPU buffers (stars, galaxy, aurora) and draws them with the position-color program.
6. `t1deedyn.mixins.json` registers both sky mixins.

## Resource inventory

- No CustomSky texture assets are present under `src/main/resources/assets`.
- No custom shader JSON or shader source is present.
- Existing CustomSky visuals are generated as CPU-side vertex geometry and uploaded to `VertexBuffer`.
- Existing GUI implementation is in `BlackCloverScreen`; this audit does not propose changing the menu layout.

## Findings

### Critical visual limitations

- Stars are currently 220 same-plane quads with only a two-way tint distinction. They do not use a spherical distribution, star classes, per-star phase, or independent twinkle.
- Galaxy is three rows of connected translucent quads. It has no nebula noise mask, dust field, or spiral star structure.
- Aurora is four static wave bands. Its vertex positions are uploaded once and never animated.
- Geometry modes are hard-coded: stars for mode >= 4, galaxy for modes 5/9/10, aurora only for mode 8. There are no independent component toggles or palettes.
- The current geometry is not a physically distributed celestial-sphere data set. The first stage must replace this with sphere-based star positions before more layers are added.

### Resource and render-state risks

- Static buffers have no explicit release path in `CustomSkyGeometryRenderer`.
- Render state is forced to selected values in `finally` rather than restoring the exact prior blend/depth/cull/shader state.
- No runtime validation has been performed on GL4ES, MobileGlues or LTW. A successful Gradle build alone cannot establish compatibility.
- The mixin target and descriptor are pinned to the 1.21.0 Yarn signature; keep this target unchanged unless a verified 1.21.0 mapping/source check justifies a change.

## Ordered implementation plan

1. Stars 2.0: deterministic spherical distribution, distinct size/brightness/color populations, rare local glow geometry, quality-aware counts, explicit GPU buffer lifecycle. Add independent twinkle only after a low-allocation implementation is validated.
2. Aurora 2.0: animated curtain geometry with deterministic time-based deformation and palette parameters.
3. Galaxy/Nebula 2.0: spherical/curved layers and soft procedural masks that do not require mandatory shaders.
4. Sun/Moon and atmosphere integration.
5. Clouds only after auditing vanilla cloud rendering and weather interaction.
6. Settings/presets, preserving the current GUI structure.
7. Full build and runtime matrix.

## Stage 1 status

Source/resource map and critical risks documented. No claim of visual or runtime validation is made.


## Stage 3 — Aurora 2.0 implementation (source status)

Revision: `e6b4713fcdd46e446e00d4b009dbd91094efdd40`

- Replaced the single static Aurora buffer with three independently cached GPU curtain layers.
- Each layer has its own spatial wave profile, width, height offset, palette tint, alpha and phase offset.
- Motion is derived deterministically from world time plus render tick interpolation; no per-frame random values are used.
- Per-frame movement uses a reusable matrix scratch object and cached vertex buffers. No new geometry buffers are built during ordinary frames.
- Buffers are released through the existing WorldRenderer close hook.

Limitations not yet addressed: dedicated Aurora GUI controls/palettes, night-only fade, volumetric/noise-textured curtain detail and runtime validation on mobile renderers. The current implementation is a lightweight geometry-based animation, not a claim of photorealistic volumetric aurora.


## Stage 4 — Galaxy / Nebula 2.0 implementation (source status)

Revision: `54315272cb5ab86fc58472ef32dd5be0f14b3db8`

- Replaced the former flat three-row galaxy strip with a curved celestial-sphere layer at a fixed sky radius.
- Added multiple deterministic nebula haze bands, a narrow brighter core, broken dark dust lanes and bounded star concentrations along curved arms.
- Geometry density follows the existing LOW / MEDIUM / HIGH sky quality setting.
- Galaxy geometry remains GPU-cached and is rebuilt only when missing, closed or when quality changes; old buffers are closed before replacement.
- No shader files, textures, mandatory post-processing or per-frame geometry generation were added.

Validation limits: this is procedural position-color geometry with alpha gradients, not a volumetric/noise-textured nebula. Gradle compilation and source review are required next; visual appearance and compatibility with GL4ES, MobileGlues and LTW still require in-game testing.
