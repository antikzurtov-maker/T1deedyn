package dev.t1deedyn;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Random;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/**
 * Static, GPU-resident decorative sky layers.
 * Geometry is generated and uploaded once on the render thread, then reused.
 */
public final class CustomSkyGeometryRenderer {
    private static VertexBuffer stars;
    private static VertexBuffer galaxy;
    private static final VertexBuffer[] auroraLayers = new VertexBuffer[3];
    private static final Matrix4f AURORA_VIEW = new Matrix4f();
    private static int starsQuality = -1;
    private static int galaxyQuality = -1;
    private static int auroraQuality = -1;
    private static final int[][] AURORA_PALETTES = {
            {0x13A98F, 0x27E6B5, 0x32CFEA, 0x9A7BFF},
            {0x1675C9, 0x25C6E8, 0x55E5C1, 0xB18BFF},
            {0x6256C9, 0x8B6DEB, 0xD17BE8, 0x55BCEB}
    };

    private CustomSkyGeometryRenderer() {}

    public static void release() {
        if (stars != null) { stars.close(); stars = null; }
        if (galaxy != null) { galaxy.close(); galaxy = null; }
        for (int i = 0; i < auroraLayers.length; i++) {
            if (auroraLayers[i] != null) { auroraLayers[i].close(); auroraLayers[i] = null; }
        }
        starsQuality = -1;
        galaxyQuality = -1;
        auroraQuality = -1;
    }

    public static void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, net.minecraft.client.world.ClientWorld world, float tickDelta) {
        if (!CustomSkyRenderer.shouldRenderGeometry(world)) return;

        int mode = CustomSkyRenderer.geometryMode();
        float opacity = CustomSkyRenderer.geometryOpacity();
        if (opacity <= 0.001f) return;

        // Celestial overlays sit above vanilla sky geometry, so fade them with
        // weather as well; otherwise stars and aurora remain unnaturally crisp
        // through heavy rain and thunderstorms.
        float rain = world.getRainGradient(tickDelta);
        float thunder = world.getThunderGradient(tickDelta);
        float weatherVisibility = 1.0f - rain * 0.48f - thunder * 0.22f;
        opacity *= Math.max(0.0f, Math.min(1.0f, weatherVisibility));
        if (opacity <= 0.001f) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            if (mode >= 4) drawStars(viewMatrix, projectionMatrix, opacity);
            if (mode == 5 || mode == 9 || mode == 10) drawGalaxy(viewMatrix, projectionMatrix, opacity);
            if (mode == 8) drawAurora(viewMatrix, projectionMatrix, opacity, world.getTime() + tickDelta);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void drawStars(Matrix4f view, Matrix4f projection, float opacity) {
        int quality = Math.max(0, Math.min(2, ModConfig.skyQuality));
        if (stars == null || stars.isClosed() || starsQuality != quality) {
            if (stars != null && !stars.isClosed()) stars.close();
            stars = buildStars(quality);
            starsQuality = quality;
        }
        draw(stars, view, projection, 1.0f, 1.0f, 1.0f, opacity);
    }

    private static void drawGalaxy(Matrix4f view, Matrix4f projection, float opacity) {
        int quality = Math.max(0, Math.min(2, ModConfig.skyQuality));
        if (galaxy == null || galaxy.isClosed() || galaxyQuality != quality) {
            if (galaxy != null && !galaxy.isClosed()) galaxy.close();
            galaxy = buildGalaxy(quality);
            galaxyQuality = quality;
        }
        draw(galaxy, view, projection, 1.0f, 0.82f, 1.0f, opacity);
    }

    /**
     * Three independent GPU-resident curtain layers. Their phase offsets and tiny
     * time-based transforms create slow continuous motion without rebuilding buffers.
     */
    private static void drawAurora(Matrix4f view, Matrix4f projection, float opacity, float worldTime) {
        int quality = Math.max(0, Math.min(2, ModConfig.skyQuality));
        if (auroraQuality != quality) {
            for (int i = 0; i < auroraLayers.length; i++) {
                if (auroraLayers[i] != null && !auroraLayers[i].isClosed()) auroraLayers[i].close();
                auroraLayers[i] = null;
            }
            auroraQuality = quality;
        }
        float motionSpeed = (float) Math.max(0.25, Math.min(2.5, ModConfig.auroraSpeed));
        int activeLayers = quality == 0 ? 2 : auroraLayers.length;
        for (int layer = 0; layer < activeLayers; layer++) {
            if (auroraLayers[layer] == null || auroraLayers[layer].isClosed()) {
                auroraLayers[layer] = buildAuroraLayer(layer, quality);
            }
            float phase = worldTime * (0.0016f + layer * 0.00045f) * motionSpeed + layer * 2.17f;
            float secondaryPhase = worldTime * (0.00072f + layer * 0.00016f) * motionSpeed + layer * 1.31f;
            float sway = (float) Math.sin(phase) * (0.0018f + layer * 0.00045f)
                    + (float) Math.sin(secondaryPhase * 1.37f) * 0.00055f;
            float drift = (float) Math.sin(phase * 0.63f + 1.4f) * 0.10f
                    + (float) Math.sin(secondaryPhase) * 0.035f;
            float verticalFlow = (float) Math.sin(phase * 0.42f) * 0.035f
                    + (float) Math.sin(secondaryPhase * 0.81f + 0.6f) * 0.012f;
            AURORA_VIEW.set(view).rotateY(sway).translate(drift, verticalFlow, 0.0f);
            float layerAlpha = opacity * (0.78f - layer * 0.13f);
            draw(auroraLayers[layer], AURORA_VIEW, projection,
                    0.82f + layer * 0.05f, 1.0f, 0.94f + layer * 0.02f, layerAlpha);
        }
    }

    private static void draw(VertexBuffer buffer, Matrix4f view, Matrix4f projection,
                             float red, float green, float blue, float alpha) {
        RenderSystem.setShaderColor(red, green, blue, alpha);
        buffer.bind();
        buffer.draw(view, projection, GameRenderer.getPositionColorProgram());
    }

    /**
     * Deterministic celestial-sphere star field. Most stars are uniform; a minority
     * are softly concentrated around a broad galactic band. No random work occurs per frame.
     */
    private static VertexBuffer buildStars(int quality) {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Random random = new Random(0x71DEED1L);
        int count = quality == 0 ? 180 : quality == 2 ? 900 : 480;
        for (int i = 0; i < count; i++) {
            double y;
            double angle;
            if (random.nextFloat() < 0.34f) {
                y = clamp(random.nextGaussian() * 0.20 + 0.08, -0.78, 0.78);
                angle = random.nextDouble() * Math.PI * 2.0;
            } else {
                y = random.nextDouble() * 2.0 - 1.0;
                angle = random.nextDouble() * Math.PI * 2.0;
            }
            double horizontal = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            float dx = (float) (horizontal * Math.cos(angle));
            float dy = (float) y;
            float dz = (float) (horizontal * Math.sin(angle));

            float roll = random.nextFloat();
            float size;
            int red, green, blue, alpha;
            if (roll < 0.68f) { // tiny, distant stars
                size = 0.055f + random.nextFloat() * 0.035f;
                red = 190 + random.nextInt(35); green = 205 + random.nextInt(35); blue = 225 + random.nextInt(30);
                alpha = 100 + random.nextInt(75);
            } else if (roll < 0.94f) { // normal stars
                size = 0.09f + random.nextFloat() * 0.055f;
                int palette = random.nextInt(5);
                red = palette == 1 ? 255 : palette == 2 ? 185 : palette == 3 ? 220 : 225;
                green = palette == 1 ? 232 : palette == 2 ? 215 : palette == 3 ? 190 : 235;
                blue = palette == 1 ? 205 : palette == 2 ? 255 : palette == 3 ? 255 : 255;
                alpha = 145 + random.nextInt(85);
            } else { // rare bright stars
                size = 0.16f + random.nextFloat() * 0.10f;
                int palette = random.nextInt(4);
                red = palette == 0 ? 255 : palette == 1 ? 190 : palette == 2 ? 220 : 245;
                green = palette == 0 ? 244 : palette == 1 ? 220 : palette == 2 ? 205 : 230;
                blue = palette == 0 ? 220 : palette == 1 ? 255 : palette == 2 ? 255 : 255;
                alpha = 210 + random.nextInt(46);
                // Two restrained halo layers around only the rare bright stars.
                sphereQuad(builder, dx, dy, dz, 96.0f, size * 3.2f, red, green, blue, 16);
                sphereQuad(builder, dx, dy, dz, 96.0f, size * 1.9f, red, green, blue, 30);
            }
            sphereQuad(builder, dx, dy, dz, 96.0f, size, red, green, blue, alpha);
        }
        return upload(builder);
    }

    private static void sphereQuad(BufferBuilder builder, float dx, float dy, float dz,
                                   float radius, float size, int red, int green, int blue, int alpha) {
        // Tangent basis keeps each tiny star patch aligned to the celestial sphere,
        // rather than laying every star on one camera-facing XY plane.
        float upX = 0.0f, upY = 1.0f, upZ = 0.0f;
        float rightX = dy * upZ - dz * upY;
        float rightY = dz * upX - dx * upZ;
        float rightZ = dx * upY - dy * upX;
        float length = (float) Math.sqrt(rightX * rightX + rightY * rightY + rightZ * rightZ);
        if (length < 0.0001f) {
            rightX = 1.0f; rightY = 0.0f; rightZ = 0.0f;
            length = 1.0f;
        }
        rightX /= length; rightY /= length; rightZ /= length;
        float tangentX = dy * rightZ - dz * rightY;
        float tangentY = dz * rightX - dx * rightZ;
        float tangentZ = dx * rightY - dy * rightX;

        float cx = dx * radius, cy = dy * radius, cz = dz * radius;
        float rx = rightX * size, ry = rightY * size, rz = rightZ * size;
        float tx = tangentX * size, ty = tangentY * size, tz = tangentZ * size;
        vertex(builder, cx - rx - tx, cy - ry - ty, cz - rz - tz, red, green, blue, alpha);
        vertex(builder, cx + rx - tx, cy + ry - ty, cz + rz - tz, red, green, blue, alpha);
        vertex(builder, cx + rx + tx, cy + ry + ty, cz + rz + tz, red, green, blue, alpha);
        vertex(builder, cx - rx + tx, cy - ry + ty, cz - rz + tz, red, green, blue, alpha);
    }

    /**
     * Curved galaxy shell: broad nebula haze, a brighter galactic core, dark dust
     * lanes and deterministic star clusters. All vertices are baked once per quality.
     */
    private static VertexBuffer buildGalaxy(int quality) {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Random random = new Random(0x6A1A7EEDL);
        int segments = quality == 0 ? 72 : quality == 2 ? 168 : 112;
        int bands = quality == 0 ? 3 : quality == 2 ? 6 : 4;
        float radius = 94.0f;

        // Wide, feathered nebula clouds following a curved galactic plane.
        for (int band = 0; band < bands; band++) {
            float bandOffset = (band - (bands - 1) * 0.5f) * 0.035f;
            float bandWidth = quality == 0 ? 0.105f : 0.14f;
            int red = band % 3 == 0 ? 74 : band % 3 == 1 ? 112 : 150;
            int green = band % 3 == 0 ? 48 : band % 3 == 1 ? 62 : 88;
            int blue = band % 3 == 0 ? 166 : band % 3 == 1 ? 208 : 236;
            for (int i = 0; i < segments; i++) {
                float a0 = (float) (-Math.PI + (Math.PI * 2.0 * i) / segments);
                float a1 = i == segments - 1 ? (float) -Math.PI
                        : (float) (-Math.PI + (Math.PI * 2.0 * (i + 1)) / segments);
                float wave0 = (float) Math.sin(a0 * 2.1f + band * 1.7f) * 0.075f
                        + (float) Math.sin(a0 * 5.3f - band) * 0.022f;
                float wave1 = (float) Math.sin(a1 * 2.1f + band * 1.7f) * 0.075f
                        + (float) Math.sin(a1 * 5.3f - band) * 0.022f;
                float low0 = bandOffset + wave0 - bandWidth;
                float high0 = bandOffset + wave0 + bandWidth;
                float low1 = bandOffset + wave1 - bandWidth;
                float high1 = bandOffset + wave1 + bandWidth;
                int alpha = quality == 0 ? 18 : 25;
                sphericalGradientQuad(builder, a0, a1, low0, high0, low1, high1, radius,
                        red, green, blue, 0, red + 24, green + 22, Math.min(255, blue + 18), alpha);
            }
        }

        // Narrow luminous core and broken dark dust lanes add depth to the nebula.
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (-Math.PI + (Math.PI * 2.0 * i) / segments);
            float a1 = i == segments - 1 ? (float) -Math.PI
                    : (float) (-Math.PI + (Math.PI * 2.0 * (i + 1)) / segments);
            float core0 = (float) Math.sin(a0 * 2.0f + 0.4f) * 0.035f;
            float core1 = (float) Math.sin(a1 * 2.0f + 0.4f) * 0.035f;
            sphericalGradientQuad(builder, a0, a1, core0 - 0.035f, core0 + 0.035f,
                    core1 - 0.035f, core1 + 0.035f, radius - 0.18f,
                    154, 112, 224, 0, 196, 164, 255, quality == 0 ? 32 : 46);
            if (i % 5 != 0 && i % 7 != 0) {
                float dust = (float) Math.sin(a0 * 2.0f + 0.4f) * 0.008f;
                sphericalGradientQuad(builder, a0, a1, dust - 0.010f, dust + 0.010f,
                        dust - 0.010f, dust + 0.010f, radius - 0.12f,
                        10, 8, 28, 0, 14, 10, 34, 62);
            }
        }

        // Dense but bounded star concentrations along two curved spiral arms.
        int clusterStars = quality == 0 ? 90 : quality == 2 ? 320 : 180;
        for (int i = 0; i < clusterStars; i++) {
            float arm = (i & 1) == 0 ? 1.0f : -1.0f;
            float angle = (float) (random.nextDouble() * Math.PI * 2.0 - Math.PI);
            float spiral = (float) Math.sin(angle * 1.65f + arm * 1.2f) * 0.12f;
            float latitude = spiral + (float) (random.nextGaussian() * 0.045);
            float longitude = angle + (float) (random.nextGaussian() * 0.055);
            float size = 0.035f + random.nextFloat() * (quality == 2 ? 0.045f : 0.032f);
            int alpha = 90 + random.nextInt(130);
            int tint = random.nextInt(4);
            int red = tint == 0 ? 190 : tint == 1 ? 220 : 236;
            int green = tint == 2 ? 190 : 210 + random.nextInt(36);
            int blue = tint == 1 ? 255 : 230 + random.nextInt(26);
            float cosLatitude = (float) Math.cos(latitude);
            float directionX = cosLatitude * (float) Math.sin(longitude);
            float directionY = (float) Math.sin(latitude);
            float directionZ = -cosLatitude * (float) Math.cos(longitude);
            sphereQuad(builder, directionX, directionY, directionZ, radius - 0.35f,
                    size, red, green, blue, alpha);
        }
        return upload(builder);
    }

    private static void sphericalGradientQuad(BufferBuilder builder, float angle0, float angle1,
                                               float low0, float high0, float low1, float high1,
                                               float radius, int r1, int g1, int b1, int a1,
                                               int r2, int g2, int b2, int a2) {
        float cosLow0 = (float) Math.cos(low0);
        float sinLow0 = (float) Math.sin(low0);
        float cosLow1 = (float) Math.cos(low1);
        float sinLow1 = (float) Math.sin(low1);
        float cosHigh0 = (float) Math.cos(high0);
        float sinHigh0 = (float) Math.sin(high0);
        float cosHigh1 = (float) Math.cos(high1);
        float sinHigh1 = (float) Math.sin(high1);
        float sinAngle0 = (float) Math.sin(angle0);
        float cosAngle0 = (float) Math.cos(angle0);
        float sinAngle1 = (float) Math.sin(angle1);
        float cosAngle1 = (float) Math.cos(angle1);

        vertex(builder, cosLow0 * sinAngle0 * radius, sinLow0 * radius,
                -cosLow0 * cosAngle0 * radius, r1, g1, b1, a1);
        vertex(builder, cosLow1 * sinAngle1 * radius, sinLow1 * radius,
                -cosLow1 * cosAngle1 * radius, r1, g1, b1, a1);
        vertex(builder, cosHigh1 * sinAngle1 * radius, sinHigh1 * radius,
                -cosHigh1 * cosAngle1 * radius, r2, g2, b2, a2);
        vertex(builder, cosHigh0 * sinAngle0 * radius, sinHigh0 * radius,
                -cosHigh0 * cosAngle0 * radius, r2, g2, b2, a2);
    }

    private static VertexBuffer buildAuroraLayer(int layer, int quality) {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        int segments = quality == 0 ? 36 : quality == 2 ? 108 : 72;
        float width = 1.2f + layer * 0.48f;
        float baseHeight = 25.0f + layer * 2.4f;
        for (int i = 0; i < segments; i++) {
            float x0 = -82.0f + i * (164.0f / segments);
            float x1 = -82.0f + (i + 1) * (164.0f / segments);
            int color = auroraPaletteColor(layer, (i + 0.5f) / segments);
            int edgeColor = auroraMix(color, 0x07121F, 0.24f);
            int coreColor = auroraMix(color, 0xE8FFFF, 0.48f);
            int red = (color >> 16) & 255;
            int green = (color >> 8) & 255;
            int blue = color & 255;
            int edgeRed = (edgeColor >> 16) & 255;
            int edgeGreen = (edgeColor >> 8) & 255;
            int edgeBlue = edgeColor & 255;
            int coreRed = (coreColor >> 16) & 255;
            int coreGreen = (coreColor >> 8) & 255;
            int coreBlue = coreColor & 255;
            float wave0 = (float) Math.sin(x0 * (0.035f + layer * 0.006f) + layer * 1.7f) * (5.8f + layer);
            float wave1 = (float) Math.sin(x1 * (0.035f + layer * 0.006f) + layer * 1.7f) * (5.8f + layer);
            float fine0 = (float) Math.sin(x0 * 0.12f + layer * 2.1f) * 1.35f;
            float fine1 = (float) Math.sin(x1 * 0.12f + layer * 2.1f) * 1.35f;
            float y0 = baseHeight + wave0 + fine0;
            float y1 = baseHeight + wave1 + fine1;

            // Sparse vertical folds hang from the curtain's bright crest. They are
            // baked into the static mesh, with deterministic variation and a soft
            // alpha fade, so no geometry or temporary objects are created per frame.
            if (i % 3 == layer % 3) {
                float foldPhase = i * 1.73f + layer * 2.1f;
                float foldVariation = (float) Math.sin(foldPhase) * 0.5f + 0.5f;
                float foldX = (x0 + x1) * 0.5f;
                float foldTop = (y0 + y1) * 0.5f + width * 0.58f;
                float foldHeight = 5.5f + foldVariation * 7.0f;
                float foldHalfWidth = 0.28f + foldVariation * 0.42f;
                int foldAlpha = 18 + (int) (foldVariation * 18.0f);
                auroraFold(builder, foldX, foldTop, foldHalfWidth, foldHeight,
                        -93.02f - layer * 0.15f,
                        coreRed, coreGreen, coreBlue, foldAlpha);
            }

            // Follow the actual wave at both segment ends. The old horizontal
            // gradient helper flattened the lower edge and produced a stiff ribbon.
            auroraRibbon(builder, x0, y0, x1, y1, width, -93.0f - layer * 0.15f,
                    edgeRed, edgeGreen, edgeBlue, 18,
                    coreRed, coreGreen, coreBlue, 86 - layer * 13);
            auroraRibbon(builder, x0, y0, x1, y1, width * 1.8f, -93.0f - layer * 0.15f,
                    edgeRed, edgeGreen, edgeBlue, 2, red, green, blue, 18 - layer * 3);
        }
        return upload(builder);
    }

    private static int auroraPaletteColor(int layer, float position) {
        int[] palette = AURORA_PALETTES[Math.max(0, Math.min(2, layer))];
        float scaled = Math.max(0.0f, Math.min(0.9999f, position)) * (palette.length - 1);
        int index = (int) scaled;
        float blend = scaled - index;
        return auroraMix(palette[index], palette[index + 1], blend);
    }

    private static int auroraMix(int first, int second, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int red = Math.round(((first >> 16) & 255) * (1.0f - t) + ((second >> 16) & 255) * t);
        int green = Math.round(((first >> 8) & 255) * (1.0f - t) + ((second >> 8) & 255) * t);
        int blue = Math.round((first & 255) * (1.0f - t) + (second & 255) * t);
        return (red << 16) | (green << 8) | blue;
    }

    private static void auroraFold(BufferBuilder builder,
                                   float centerX, float topY, float halfWidth, float height, float z,
                                   int red, int green, int blue, int topAlpha) {
        float left = centerX - halfWidth;
        float right = centerX + halfWidth;
        float bottomY = topY - height;
        vertex(builder, left, topY, z, red, green, blue, topAlpha);
        vertex(builder, right, topY, z, red, green, blue, topAlpha);
        vertex(builder, right, bottomY, z, red, green, blue, 0);
        vertex(builder, left, bottomY, z, red, green, blue, 0);
    }

    private static void auroraRibbon(BufferBuilder builder,
                                     float x0, float centerY0, float x1, float centerY1,
                                     float halfWidth, float z,
                                     int edgeRed, int edgeGreen, int edgeBlue, int edgeAlpha,
                                     int centerRed, int centerGreen, int centerBlue, int centerAlpha) {
        vertex(builder, x0, centerY0 - halfWidth, z,
                edgeRed, edgeGreen, edgeBlue, edgeAlpha);
        vertex(builder, x1, centerY1 - halfWidth, z,
                edgeRed, edgeGreen, edgeBlue, edgeAlpha);
        vertex(builder, x1, centerY1 + halfWidth, z,
                centerRed, centerGreen, centerBlue, centerAlpha);
        vertex(builder, x0, centerY0 + halfWidth, z,
                centerRed, centerGreen, centerBlue, centerAlpha);
    }

    private static void quad(BufferBuilder builder, float left, float bottom, float right, float top, float z,
                             int red, int green, int blue, int alpha) {
        vertex(builder, left, bottom, z, red, green, blue, alpha);
        vertex(builder, right, bottom, z, red, green, blue, alpha);
        vertex(builder, right, top, z, red, green, blue, alpha);
        vertex(builder, left, top, z, red, green, blue, alpha);
    }

    private static void quadGradient(BufferBuilder builder, float left, float bottom, float right, float top, float z,
                                     int r1, int g1, int b1, int a1, int r2, int g2, int b2, int a2) {
        vertex(builder, left, bottom, z, r1, g1, b1, a1);
        vertex(builder, right, bottom, z, r1, g1, b1, a1);
        vertex(builder, right, top, z, r2, g2, b2, a2);
        vertex(builder, left, top, z, r2, g2, b2, a2);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void vertex(BufferBuilder builder, float x, float y, float z,
                               int red, int green, int blue, int alpha) {
        builder.vertex(x, y, z).color(red, green, blue, alpha);
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        try (BuiltBuffer built = builder.end()) {
            buffer.bind();
            buffer.upload(built);
        } finally {
            VertexBuffer.unbind();
        }
        return buffer;
    }
}
