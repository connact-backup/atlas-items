package com.atlasitems.mixin;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.ui.ItemBrowserOverlay;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress(JIIII)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$togglePanelKey(long window, int key, int scancode, int action, int modifiers,
            CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null || window != mc.getWindow().getWindow()
                || mc.getOverlay() != null) {
            return;
        }
        Screen screen = mc.screen;
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return;
        }
        if (!AtlasItemsClient.matchesTogglePanelKey(key, scancode)) {
            return;
        }
        ItemBrowserOverlay overlay = AtlasItemsClient.getOverlay(screen);
        if (overlay != null && overlay.handlePanelToggleKey()) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped(JII)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$charTyped(long window, int codepoint, int modifiers, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (window != mc.getWindow().getWindow() || mc.getOverlay() != null) {
            return;
        }
        Screen screen = mc.screen;
        if (screen instanceof AbstractContainerScreen<?>) {
            ItemBrowserOverlay overlay = AtlasItemsClient.getOverlay(screen);
            if (overlay != null && overlay.charTyped(codepoint, modifiers)) {
                ci.cancel();
            }
        }
    }
}
