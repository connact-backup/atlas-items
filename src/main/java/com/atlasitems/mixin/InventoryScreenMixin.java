package com.atlasitems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.compat.TrinketsCompat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(
            method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;)V",
                    shift = At.Shift.AFTER))
    private void atlasitems$clearTrinketsSelectionAfterUpdate(GuiGraphics gui, int mouseX, int mouseY,
            float partialTick, CallbackInfo ci) {
        if (AtlasItemsClient.isPopupOpen()) {
            TrinketsCompat.clearSelection();
        }
    }
}
