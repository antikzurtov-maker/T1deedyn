package dev.t1deedyn.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.t1deedyn.CustomSkyRenderer;
import dev.t1deedyn.ModConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Replaces only the two vanilla celestial textures while CustomSky is active.
 * Vanilla geometry, celestial rotation and moon-phase UV selection remain intact.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererCelestialTextureMixin {
    @Shadow @Final private static Identifier MOON_PHASES;
    @Shadow @Final private static Identifier SUN;

    private static final Identifier BLACKCLOVER_MOON =
            Identifier.of("t1deedyn", "textures/environment/custom_moon_phases.png");
    private static final Identifier[] BLACKCLOVER_CLOVER_MOONS = {
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_green.png"),
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_purple.png"),
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_red.png"),
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_blue.png"),
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_gold.png"),
            Identifier.of("t1deedyn", "textures/environment/custom_clover_moon_pink.png")
    };
    private static final Identifier BLACKCLOVER_EYE_SUN =
            Identifier.of("t1deedyn", "textures/environment/custom_eye_sun.png");
    private static final Identifier BLACKCLOVER_EYE_MOON =
            Identifier.of("t1deedyn", "textures/environment/custom_eye_moon_phases.png");
    private static final Identifier BLACKCLOVER_SUN =
            Identifier.of("t1deedyn", "textures/environment/custom_sun.png");

    @Redirect(
            method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/util/Identifier;)V"
            )
    )
    private void blackclover$replaceCelestialTexture(int textureUnit, Identifier texture) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (CustomSkyRenderer.shouldUseCustomCelestialTextures(world)) {
            if (MOON_PHASES.equals(texture)) {
                texture = switch (ModConfig.skyMoonStyle) {
                    case 1 -> BLACKCLOVER_CLOVER_MOONS[Math.max(0, Math.min(5, ModConfig.skyCloverColor))];
                    case 2 -> BLACKCLOVER_EYE_MOON;
                    default -> BLACKCLOVER_MOON;
                };
            } else if (SUN.equals(texture)) {
                texture = ModConfig.skySunStyle == 1 ? BLACKCLOVER_EYE_SUN : BLACKCLOVER_SUN;
            }
        }
        RenderSystem.setShaderTexture(textureUnit, texture);
    }
}
