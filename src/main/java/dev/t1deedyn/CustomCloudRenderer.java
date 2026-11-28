package dev.t1deedyn;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Random;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Custom Overworld cloud sheet for Minecraft 1.21.0.
 * The mesh is deterministic and GPU-resident; only the view transform changes per frame.
 */
public final class CustomCloudRenderer {
    private static VertexBuffer fastClouds;
    private static VertexBuffer fancyClouds;
    private static final Matrix4f CLOUD_VIEW = new Matrix4f();
    private static int builtQuality = -1;

    private CustomCloudRenderer() {}

    public static boolean render(Matrix4f view, Matrix4f projection, ClientWorld world,
                                 float tickDelta, double cameraY) {
        if (!CustomSkyRenderer.shouldRenderClouds(world)) return false;
        var client = net.minecraft.client.MinecraftClient.getInstance();
        CloudRenderMode vanillaMode = client.options.getCloudRenderModeValue();
        if (vanillaMode == CloudRenderMode.OFF) return true;

        int quality = Math.max(0, Math.min(2, ModConfig.skyQuality));
        if (builtQuality != quality || fastClouds == null || fastClouds.isClosed()
                || fancyClouds == null || fancyClouds.isClosed()) {
            release();
            fastClouds = buildClouds(quality, false);
            fancyClouds = buildClouds(quality, true);
            builtQuality = quality;
        }

        Vec3d color = world.getCloudsColor(tickDelta);
        float rain = world.getRainGradient(tickDelta);
        float alpha = (float) Math.max(0.18, Math.min(1.0, ModConfig.skyIntensity));
        alpha *= 1.0f - rain * 0.34f;
        float red = (float) Math.max(0.0, Math.min(1.0, color.x));
        float green = (float) Math.max(0.0, Math.min(1.0, color.y));
        float blue = (float) Math.max(0.0, Math.min(1.0, color.z));

        boolean fancy = vanillaMode == CloudRenderMode.FANCY;
        VertexBuffer mesh = fancy ? fancyClouds : fastClouds;
        double time = world.getTime() + tickDelta;
        float driftX = (float) (Math.sin(time * 0.0007) * 1.8);
        float driftZ = (float) (time * 0.00035 % 32.0);
        CLOUD_VIEW.set(view).translate(0.0f, (float) (192.0 - cameraY), 0.0f)
                .translate(driftX, 0.0f, driftZ);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShaderColor(red, green, blue, alpha);
            mesh.bind();
            mesh.draw(CLOUD_VIEW, projection, GameRenderer.getPositionColorProgram());
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
        return true;
    }

    public static void release() {
        if (fastClouds != null) { fastClouds.close(); fastClouds = null; }
        if (fancyClouds != null) { fancyClouds.close(); fancyClouds = null; }
        builtQuality = -1;
    }

    private static VertexBuffer buildClouds(int quality, boolean fancy) {
        BufferBuilder builder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Random random = new Random(0xC10D5EEDL);
        int cells = quality == 0 ? 12 : quality == 2 ? 24 : 18;
        float step = 256.0f / cells;
        float half = 128.0f;
        for (int z = 0; z < cells; z++) {
            for (int x = 0; x < cells; x++) {
                float nx = (x + 0.5f) / cells;
                float nz = (z + 0.5f) / cells;
                float wave = (float) (Math.sin(nx * 17.0 + nz * 8.0) * 0.16
                        + Math.cos(nz * 13.0 - nx * 5.0) * 0.12);
                float noise = random.nextFloat();
                float density = 0.47f + wave;
                if (noise < density) continue;

                float x0 = -half + x * step;
                float z0 = -half + z * step;
                float x1 = x0 + step * (0.88f + random.nextFloat() * 0.12f);
                float z1 = z0 + step * (0.88f + random.nextFloat() * 0.12f);
                float inset = fancy ? step * 0.13f : 0.0f;
                int a = fancy ? 176 : 204;
                quad(builder, x0, z0, x1, z1, 0.0f, 255, 255, 255, a);

                if (fancy) {
                    // Soft, offset upper lobes create a broken cloud silhouette instead of a tiled plane.
                    float lobe = step * (0.20f + random.nextFloat() * 0.12f);
                    quad(builder, x0 + inset, z0 + inset, x1 - inset, z1 - inset,
                            -0.16f, 255, 255, 255, 78);
                    if (random.nextBoolean()) {
                        quad(builder, x0 + lobe, z0 + lobe, x1 - lobe * 0.35f, z1 - lobe * 0.35f,
                                -0.28f, 255, 255, 255, 56);
                    }
                }
            }
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        try (BuiltBuffer built = builder.end()) {
            buffer.bind();
            buffer.upload(built);
        } finally {
            VertexBuffer.unbind();
        }
        return buffer;
    }

    private static void quad(BufferBuilder builder, float x0, float z0, float x1, float z1,
                             float y, int red, int green, int blue, int alpha) {
        builder.vertex(x0, y, z0).color(red, green, blue, alpha);
        builder.vertex(x1, y, z0).color(red, green, blue, alpha);
        builder.vertex(x1, y, z1).color(red, green, blue, alpha);
        builder.vertex(x0, y, z1).color(red, green, blue, alpha);
    }
}
