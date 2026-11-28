# CustomSky render audit (Minecraft 1.21.0)

Audited branch: `feature/custom-sky-entity-animations`

## Current implementation

- `ClientWorldSkyMixin` customizes vanilla sky color, cloud tint and star brightness.
- `WorldRendererCloudMixin` replaces Overworld vanilla cloud geometry while CustomSky is active; vanilla OFF is respected.
- `CustomCloudRenderer` now builds organic cloud banks from overlapping radial lobes with feathered transparent edges. FAST/FANCY meshes are deterministic, cached on the GPU and released with WorldRenderer.
- Cloud sheet placement uses the renderClouds camera coordinates and vanilla Overworld cloud altitude Y=192.
- `WorldRendererSkyMixin` adds cached star, galaxy and aurora geometry after vanilla sky rendering.
- `WorldRendererCelestialTextureMixin` replaces sun and moon texture identifiers while retaining vanilla celestial geometry, rotation and moon-phase UV selection.
- Clover moon can be disabled through the existing CustomSky setting.

## Celestial texture resources

- `custom_eye_sun.png`: 64x64 RGBA eye/sun emblem with transparent corners and a warm corona.
- `custom_clover_moon_phases.png`: 256x128 RGBA 4x2 atlas with eight clover-shaped lunar phases.
- Both resources were regenerated as valid PNGs and verified with Pillow before packaging.

## Cloud behavior

- FAST and FANCY select separate cached mesh densities.
- OFF cancels the custom draw and leaves vanilla's OFF behavior intact.
- World cloud tint and rain fade are sampled at render tick.
- No per-frame mesh construction or random generation occurs.
- The cloud mesh uses rounded radial lobes and alpha-feathered outer rings rather than square cell quads.

## Validation status

- API target remains Minecraft 1.21.0, Yarn 1.21+build.9, Java 21.
- Texture dimensions, RGBA decoding and atlas dimensions checked locally.
- GitHub Actions compilation and final JAR resource inspection are still required.
- Runtime appearance, camera movement, weather transitions, all eight moon phases and Pojav renderers require in-game confirmation.
