package com.atlasitems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.compat.TrinketsCompat;
import com.atlasitems.ui.ItemBrowserOverlay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow
    protected boolean isQuickCrafting;

    private static boolean atlasitems$blockedByPopup() {
        return AtlasItemsClient.isPopupOpen() && !AtlasItemsClient.isRenderingPopup();
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void atlasitems$clearTrinketsSelectionOnRender(GuiGraphics gui, int mouseX, int mouseY,
            float partialTick, CallbackInfo ci) {
        if (AtlasItemsClient.isPopupOpen()) {
            TrinketsCompat.clearSelection();
        }
    }

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockMouseClick(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockMouseRelease(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(true);
            return;
        }
        Screen screen = (Screen) (Object) this;
        ItemBrowserOverlay overlay = AtlasItemsClient.getOverlay(screen);
        if (overlay != null && overlay.shouldClearDrop(mouseX, mouseY)) {
            overlay.clearCarriedDrop();
            this.isQuickCrafting = false;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged(DDIDD)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(true);
            return;
        }
        Screen screen = (Screen) (Object) this;
        ItemBrowserOverlay overlay = AtlasItemsClient.getOverlay(screen);
        if (overlay != null && overlay.mouseDragged(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed(III)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockKeyPressed(int keyCode, int scanCode, int modifiers,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ClickType;)V",
            at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockSlotClicked(Slot slot, int slotId, int mouseButton, ClickType type,
            CallbackInfo ci) {
        if (atlasitems$blockedByPopup()) {
            ci.cancel();
        }
    }

    @Inject(method = "checkHotbarKeyPressed(II)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockHotbarKey(int keyCode, int scanCode, CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "checkHotbarMouseClicked(I)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockHotbarClick(int hotbarSlot, CallbackInfo ci) {
        if (atlasitems$blockedByPopup()) {
            ci.cancel();
        }
    }

    @Inject(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At("HEAD"),
            cancellable = true)
    private void atlasitems$blockSlotHover(Slot slot, double mouseX, double mouseY,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isHovering(IIIIDD)Z", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockHoverRect(int x, int y, int width, int height, double mouseX, double mouseY,
            CallbackInfoReturnable<Boolean> cir) {
        if (atlasitems$blockedByPopup()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "renderFloatingItem(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void atlasitems$blockFloatingItem(GuiGraphics gui, ItemStack stack, int x, int y, String text,
            CallbackInfo ci) {
        if (atlasitems$blockedByPopup()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;III)V", at = @At("HEAD"), cancellable = true)
    private static void atlasitems$suppressSlotHighlight(GuiGraphics gui, int x, int y, int color, CallbackInfo ci) {
        if (atlasitems$blockedByPopup()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$suppressContainerTooltip(GuiGraphics gui, int mouseX, int mouseY, CallbackInfo ci) {
        if (atlasitems$blockedByPopup()) {
            ci.cancel();
        }
    }
}
