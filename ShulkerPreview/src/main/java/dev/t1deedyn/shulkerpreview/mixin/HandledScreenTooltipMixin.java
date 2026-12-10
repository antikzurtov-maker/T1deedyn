package dev.t1deedyn.shulkerpreview.mixin;

import dev.t1deedyn.shulkerpreview.ShulkerPreviewClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenTooltipMixin {
    @Shadow
    protected Slot focusedSlot;

    @Inject(method = "drawMouseoverTooltip", at = @At("HEAD"), cancellable = true)
    private void shulkerpreview$hideVanillaShulkerTooltip(DrawContext context, int x, int y, CallbackInfo ci) {
        Slot slot = this.focusedSlot;
        if (slot == null || !slot.hasStack()) return;
        ItemStack stack = slot.getStack();
        if (ShulkerPreviewClient.shouldSuppressVanillaTooltip(stack)) {
            ci.cancel();
        }
    }
}
