package dev.t1deedyn.shulkerpreview.mixin;

import dev.t1deedyn.shulkerpreview.ShulkerPreviewClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenRenderMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void shulkerpreview$renderPreviewOnTop(DrawContext context, int mouseX, int mouseY,
                                                   float delta, CallbackInfo ci) {
        ShulkerPreviewClient.renderPreview(
                MinecraftClient.getInstance(),
                (HandledScreen<?>) (Object) this,
                context,
                mouseX,
                mouseY
        );
    }
}
