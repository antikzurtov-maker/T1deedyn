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

    private CustomSkyGeometryRenderer() {}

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
        if (stars == null || stars.isClosed()) stars = buildStars();
        draw(stars, view, projection, 0.72f, 0.82f, 1.0f, opacity);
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

    private static VertexBuffer buildStars() {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Random random = new Random(0x71DEED1L);
        for (int i = 0; i < 220; i++) {
            float x = random.nextFloat() * 148.0f - 74.0f;
            float y = random.nextFloat() * 78.0f - 39.0f;
            float size = 0.10f + random.nextFloat() * 0.22f;
            int alpha = 125 + random.nextInt(131);
            int tint = i % 7 == 0 ? 0xD9C8FFFF : 0xFFEAF5FF;
            int a = (alpha * (tint >>> 24)) / 255;
            int r = (tint >>> 16) & 255;
            int g = (tint >>> 8) & 255;
            int b = tint & 255;
            quad(builder, x - size, y - size, x + size, y + size, -96.0f, r, g, b, a);
        }
        return upload(builder);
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
