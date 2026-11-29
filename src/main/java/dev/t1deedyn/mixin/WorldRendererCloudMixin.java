package dev.t1deedyn.mixin;

import dev.t1deedyn.CustomCloudRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces vanilla Overworld cloud geometry only while CustomSky is active. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererCloudMixin {
    @Inject(
            method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void blackclover$replaceVanillaClouds(MatrixStack matrices, Matrix4f viewMatrix,
                                                   Matrix4f projectionMatrix, float tickDelta,
                                                   double cameraX, double cameraY, double cameraZ,
                                                   CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (world == null) return;
        if (CustomCloudRenderer.render(viewMatrix, projectionMatrix, world, tickDelta,
                cameraX, cameraY, cameraZ)) {
            ci.cancel();
        }
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void blackclover$releaseCloudBuffers(CallbackInfo ci) {
        CustomCloudRenderer.release();
    }
}
