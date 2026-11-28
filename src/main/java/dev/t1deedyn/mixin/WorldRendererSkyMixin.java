package dev.t1deedyn.mixin;

import dev.t1deedyn.CustomSkyGeometryRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds CustomSky's GPU-resident decorative layers after vanilla sky geometry. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererSkyMixin {
    @Inject(
            method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V",
            at = @At("TAIL")
    )
    private void blackclover$renderCustomSkyLayers(Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                                    float tickDelta, Camera camera, boolean thickFog,
                                                    Runnable fogCallback, CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world != null) {
            CustomSkyGeometryRenderer.render(viewMatrix, projectionMatrix, world, tickDelta);
        }
    }
    @Inject(method = "close", at = @At("TAIL"))
    private void blackclover$releaseCustomSkyBuffers(CallbackInfo ci) {
        CustomSkyGeometryRenderer.release();
    }

}
