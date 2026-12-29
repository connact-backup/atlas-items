package com.atlasitems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.atlasitems.AtlasItemsClient;

import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(
            method = "render(FJZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;flush()V",
                    ordinal = 0,
                    shift = At.Shift.AFTER))
    private void atlasitems$renderPopupOnTop(float partialTicks, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        AtlasItemsClient.renderOnTop();
    }
}
