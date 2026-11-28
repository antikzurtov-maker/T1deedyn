# CustomSky render audit (Minecraft 1.21.0)

Audited branch: `feature/custom-sky-entity-animations`
Audited revision: `fea263a5aa427a3d71f8dc92ab44b5abe47a01c1`

## Current implementation

- `ClientWorldSkyMixin` customizes vanilla sky color, cloud tint and star brightness.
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

Clouds are **not yet custom geometry**. The current implementation only blends the CustomSky palette into `ClientWorld.getCloudsColor(float)`. Vanilla cloud shape, render distance, FAST/FANCY/OFF behavior and weather handling remain owned by Minecraft. Do not cancel `WorldRenderer.renderClouds` or inject replacement geometry until matrix transforms, cloud-height access and render-state lifecycle are verified against the exact 1.21.0 client sources.

## Validation status

- Source/API review: performed against the pinned Minecraft 1.21.0 / Yarn build 9 target.
- Texture dimensions and PNG encoding: generated and checked locally.
- Gradle build after this resource commit: pending.
- In-game visual checks: pending.
- GL4ES, MobileGlues and LTW compatibility: pending; cannot be inferred from compilation alone.

## Remaining work

1. Build and inspect the JAR to ensure both texture assets are packaged at the exact identifiers used by the mixin.
2. Verify celestial texture appearance in all eight moon phases and day/night transitions in-game.
3. Implement custom cloud geometry only after exact 1.21.0 render-state and matrix semantics are established; preserve OFF and weather behavior.
4. Review sky render-state restoration and resource lifecycle on supported mobile renderers.
5. Complete runtime testing and update this audit with actual observations, not assumptions.
