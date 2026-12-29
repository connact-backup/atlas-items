package com.atlasitems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.atlasitems.AtlasItemsClient;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;

@Mixin(EffectRenderingInventoryScreen.class)
public abstract class EffectRenderingInventoryScreenMixin {
    @ModifyVariable(
            method = "renderEffects(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At("STORE"),
            index = 4)
    private int atlasitems$relocateEffects(int effectsLeft) {
        return AtlasItemsClient.relocateEffectsX((Screen) (Object) this, effectsLeft);
    }

    @ModifyVariable(
            method = "renderEffects(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At("STORE"),
            index = 5)
    private int atlasitems$adjustEffectsWidth(int availableWidth) {
        return AtlasItemsClient.adjustEffectsWidth((Screen) (Object) this, availableWidth);
    }
}
