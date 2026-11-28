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
    private static VertexBuffer aurora;
    private static int starsQuality = -1;

    private CustomSkyGeometryRenderer() {}

    public static void release() {
        if (stars != null) { stars.close(); stars = null; }
        if (galaxy != null) { galaxy.close(); galaxy = null; }
        if (aurora != null) { aurora.close(); aurora = null; }
        starsQuality = -1;
    }

    public static void render(Matrix4f viewMatrix, Matrix4f projectionMatrix, net.minecraft.client.world.ClientWorld world) {
        if (!CustomSkyRenderer.shouldRenderGeometry(world)) return;

        int mode = CustomSkyRenderer.geometryMode();
        float opacity = CustomSkyRenderer.geometryOpacity();
        if (opacity <= 0.001f) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            if (mode >= 4) drawStars(viewMatrix, projectionMatrix, opacity);
            if (mode == 5 || mode == 9 || mode == 10) drawGalaxy(viewMatrix, projectionMatrix, opacity);
            if (mode == 8) drawAurora(viewMatrix, projectionMatrix, opacity);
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
        if (galaxy == null || galaxy.isClosed()) galaxy = buildGalaxy();
        draw(galaxy, view, projection, 1.0f, 0.82f, 1.0f, opacity);
    }

    private static void drawAurora(Matrix4f view, Matrix4f projection, float opacity) {
        if (aurora == null || aurora.isClosed()) aurora = buildAurora();
        draw(aurora, view, projection, 0.82f, 1.0f, 0.94f, opacity);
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

    private static VertexBuffer buildGalaxy() {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        for (int layer = 0; layer < 3; layer++) {
            float width = 4.8f - layer * 1.35f;
            int red = layer == 0 ? 88 : layer == 1 ? 142 : 196;
            int green = layer == 0 ? 54 : layer == 1 ? 74 : 112;
            int blue = layer == 0 ? 184 : layer == 1 ? 226 : 255;
            for (int i = 0; i < 64; i++) {
                float x0 = -78.0f + i * 2.45f;
                float x1 = x0 + 2.5f;
                float y0 = (float) Math.sin((x0 + layer * 7.0f) * 0.035f) * 10.0f
                        + (float) Math.sin(x0 * 0.082f) * 3.0f + layer * 1.1f;
                float y1 = (float) Math.sin((x1 + layer * 7.0f) * 0.035f) * 10.0f
                        + (float) Math.sin(x1 * 0.082f) * 3.0f + layer * 1.1f;
                int alpha = (int) (layer == 0 ? 28 : layer == 1 ? 48 : 66);
                quadGradient(builder, x0, y0 - width, x1, y1 + width, -94.0f,
                        red, green, blue, alpha, red + 24, green + 16, Math.min(255, blue + 20), alpha / 2);
            }
        }
        return upload(builder);
    }

    private static VertexBuffer buildAurora() {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        for (int band = 0; band < 4; band++) {
            float width = 1.0f + band * 0.32f;
            int red = band < 2 ? 44 : 72;
            int green = 190 - band * 13;
            int blue = 158 + band * 20;
            for (int i = 0; i < 64; i++) {
                float x0 = -78.0f + i * 2.45f;
                float x1 = x0 + 2.5f;
                float y0 = 27.0f + band * 1.8f + (float) Math.sin(x0 * (0.045f + band * 0.004f) + band) * 5.2f
                        + (float) Math.sin(x0 * 0.11f) * 1.7f;
                float y1 = 27.0f + band * 1.8f + (float) Math.sin(x1 * (0.045f + band * 0.004f) + band) * 5.2f
                        + (float) Math.sin(x1 * 0.11f) * 1.7f;
                quadGradient(builder, x0, y0 - width, x1, y1 + width, -93.0f,
                        red, green, blue, 72 - band * 10, red + 35, Math.min(255, green + 28), blue, 26);
            }
        }
        return upload(builder);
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
