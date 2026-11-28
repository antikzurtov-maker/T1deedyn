# CustomSky render audit (Minecraft 1.21.0)

Audited branch: `feature/custom-sky-entity-animations`
Audited revision: `fea263a5aa427a3d71f8dc92ab44b5abe47a01c1`

## Current implementation

- `ClientWorldSkyMixin` customizes vanilla sky color, cloud tint and star brightness.\n- `WorldRendererCloudMixin` replaces Overworld vanilla cloud geometry while CustomSky is active; vanilla OFF is respected.\n- `CustomCloudRenderer` uses cached static meshes for FAST/FANCY modes and releases GPU buffers with WorldRenderer.
- `WorldRendererSkyMixin` adds cached star, galaxy and aurora geometry after vanilla sky rendering.
- `WorldRendererCelestialTextureMixin` replaces only the vanilla sun and moon texture identifiers while retaining vanilla celestial geometry, rotation and moon-phase UV selection.
- Geometry is uploaded to static GPU buffers and released from the WorldRenderer close hook.
- The custom sky is restricted to the Overworld and the existing module toggle.

## Celestial texture resources

Added:
- `assets/t1deedyn/textures/environment/custom_sun.png` (128x128 RGBA PNG): warm solar disc and restrained soft corona.
- `assets/t1deedyn/textures/environment/custom_moon_phases.png` (128x64 RGBA PNG): 4x2 atlas with eight moon phases, matching the vanilla phase-grid layout.

The moon atlas preserves transparent pixels outside the lunar disc. Vanilla geometry and phase UV selection are intentionally retained to minimize renderer and mapping risk.

## Clouds: current boundary

Clouds now use a deterministic custom GPU mesh in the Overworld while CustomSky is enabled. FAST and FANCY use separate cached meshes; OFF remains respected. Weather tint is sampled from `ClientWorld.getCloudsColor(float)`. The custom cloud sheet is positioned at the vanilla Overworld cloud altitude (Y=192). Runtime verification of camera transforms, weather and mobile renderers is still required.

## Validation status

- Source/API review: performed against the pinned Minecraft 1.21.0 / Yarn build 9 target.
- Texture dimensions and PNG encoding: generated and checked locally.
- Gradle build after custom cloud implementation: pending.
- In-game visual checks: pending.
- GL4ES, MobileGlues and LTW compatibility: pending; cannot be inferred from compilation alone.

## Remaining work

1. Build and inspect the JAR to ensure both texture assets are packaged at the exact identifiers used by the mixin.
2. Verify celestial texture appearance in all eight moon phases and day/night transitions in-game.
3. Verify custom cloud transforms, weather behavior and FAST/FANCY/OFF in-game.
4. Review sky render-state restoration and resource lifecycle on supported mobile renderers.
5. Complete runtime testing and update this audit with actual observations, not assumptions.
