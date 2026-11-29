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
 * Organic cached cloud sheets for Minecraft 1.21.0.
 * The cloud silhouettes are made from overlapping radial lobes with transparent
 * outer rings, not isolated square tiles. Meshes are uploaded once per quality.
 */
public final class CustomCloudRenderer {
    private static VertexBuffer fastClouds;
    private static VertexBuffer fancyClouds;
    private static final Matrix4f CLOUD_VIEW = new Matrix4f();
    private static int builtQuality = -1;

    private CustomCloudRenderer() {}

    public static boolean render(Matrix4f view, Matrix4f projection, ClientWorld world,
                                 float tickDelta, double cameraX, double cameraY, double cameraZ) {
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

        Vec3d vanillaCloud = world.getCloudsColor(tickDelta);
        Vec3d paletteTint = CustomSkyRenderer.cloudColor(world, tickDelta, vanillaCloud);
        float red = (float) Math.max(0.0, Math.min(1.0, 0.84 + paletteTint.x * 0.16));
        float green = (float) Math.max(0.0, Math.min(1.0, 0.84 + paletteTint.y * 0.16));
        float blue = (float) Math.max(0.0, Math.min(1.0, 0.84 + paletteTint.z * 0.16));
        float rain = world.getRainGradient(tickDelta);
        float alpha = (float) (0.88 + 0.12 * Math.max(0.0, Math.min(1.0, ModConfig.skyIntensity)));
        alpha *= 1.0f - rain * 0.18f;

        boolean fancy = vanillaMode == CloudRenderMode.FANCY;
        VertexBuffer mesh = fancy ? fancyClouds : fastClouds;
        double time = world.getTime() + tickDelta;
        float driftX = (float) (Math.sin(time * 0.00018) * 2.0);
        float driftZ = (float) (time * 0.00012 % 32.0);

        // Anchor the sheet at the camera's world position; the view matrix then
        // keeps the cloud plane at the vanilla Overworld altitude.
        CLOUD_VIEW.set(view).translate((float) cameraX, (float) (192.0 - cameraY), (float) cameraZ)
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
        Random random = new Random(0xC10D5EEDL + (fancy ? 91 : 0));
        int clusters = quality == 0 ? (fancy ? 16 : 10)
                : quality == 2 ? (fancy ? 48 : 32) : (fancy ? 30 : 20);
        float plane = 360.0f;
        float half = plane * 0.5f;
        for (int i = 0; i < clusters; i++) {
            float cx = -half + random.nextFloat() * plane;
            float cz = -half + random.nextFloat() * plane;
            float baseRadius = (fancy ? 15.0f : 18.0f) + random.nextFloat() * (fancy ? 18.0f : 14.0f);
            int lobes = fancy ? 5 + random.nextInt(4) : 3 + random.nextInt(3);
            for (int lobe = 0; lobe < lobes; lobe++) {
                double angle = (Math.PI * 2.0 * lobe / lobes) + random.nextDouble() * 0.8;
                float distance = baseRadius * (0.18f + random.nextFloat() * 0.58f);
                float x = cx + (float) Math.cos(angle) * distance;
                float z = cz + (float) Math.sin(angle) * distance;
                float rx = baseRadius * (0.48f + random.nextFloat() * 0.45f);
                float rz = baseRadius * (0.35f + random.nextFloat() * 0.42f);
                int opacity = fancy ? 224 : 210;
                radialLobe(builder, x, z, rx, rz, random.nextFloat() * 0.16f, opacity, fancy);
            }
            radialLobe(builder, cx, cz, baseRadius * 1.22f, baseRadius * 0.72f,
                    0.0f, fancy ? 174 : 156, fancy);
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

    /** Rounded lobe from concentric quad rings with a feathered transparent edge. */
    private static void radialLobe(BufferBuilder builder, float cx, float cz,
                                   float rx, float rz, float rotation, int opacity, boolean fancy) {
        final int segments = fancy ? 18 : 12;
        final float[] radii = {0.0f, 0.54f, 0.78f, 0.93f, 1.0f};
        final int[] alphas = {opacity, (int) (opacity * 0.96f), (int) (opacity * 0.70f),
                (int) (opacity * 0.24f), 0};
        for (int ring = 0; ring < radii.length - 1; ring++) {
            float inner = radii[ring];
            float outer = radii[ring + 1];
            int innerAlpha = alphas[ring];
            int outerAlpha = alphas[ring + 1];
            for (int s = 0; s < segments; s++) {
                double a0 = rotation + Math.PI * 2.0 * s / segments;
                double a1 = rotation + Math.PI * 2.0 * (s + 1) / segments;
                float ix0 = cx + (float) Math.cos(a0) * rx * inner;
                float iz0 = cz + (float) Math.sin(a0) * rz * inner;
                float ix1 = cx + (float) Math.cos(a1) * rx * inner;
                float iz1 = cz + (float) Math.sin(a1) * rz * inner;
                float ox0 = cx + (float) Math.cos(a0) * rx * outer;
                float oz0 = cz + (float) Math.sin(a0) * rz * outer;
                float ox1 = cx + (float) Math.cos(a1) * rx * outer;
                float oz1 = cz + (float) Math.sin(a1) * rz * outer;

                // Interpolate alpha across each ring so the silhouette fades fully
                // to transparent instead of ending in a visible low-alpha polygon.
                builder.vertex(ix0, 0.0f, iz0).color(255, 255, 255, innerAlpha);
                builder.vertex(ox0, 0.0f, oz0).color(255, 255, 255, outerAlpha);
                builder.vertex(ox1, 0.0f, oz1).color(255, 255, 255, outerAlpha);
                builder.vertex(ix1, 0.0f, iz1).color(255, 255, 255, innerAlpha);
            }
        }
    }

    private static void quad(BufferBuilder builder,
                             float x0, float z0, float x1, float z1,
                             float x2, float z2, float x3, float z3, int alpha) {
        builder.vertex(x0, 0.0f, z0).color(255, 255, 255, alpha);
        builder.vertex(x1, 0.0f, z1).color(255, 255, 255, alpha);
        builder.vertex(x2, 0.0f, z2).color(255, 255, 255, alpha);
        builder.vertex(x3, 0.0f, z3).color(255, 255, 255, alpha);
    }
}
