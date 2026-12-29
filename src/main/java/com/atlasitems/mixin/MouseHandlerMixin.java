package com.atlasitems.mixin;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.ui.ItemBrowserOverlay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private double xpos;

    @Shadow
    private double ypos;

    @Shadow
    private boolean ignoreFirstMove;

    @Inject(method = "onPress(JIII)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$togglePanelMouse(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS) {
            return;
        }
        if (minecraft == null || minecraft.getWindow() == null || window != minecraft.getWindow().getWindow()) {
            return;
        }
        Screen screen = minecraft.screen;
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return;
        }
        if (!AtlasItemsClient.matchesTogglePanelMouse(button)) {
            return;
        }
        ItemBrowserOverlay overlay = AtlasItemsClient.getOverlay(screen);
        if (overlay != null && overlay.handlePanelToggleKey()) {
            ci.cancel();
        }
    }

    @Inject(method = "onMove(JDD)V", at = @At("HEAD"), cancellable = true)
    private void atlasitems$blockScreenMouseMove(long window, double x, double y, CallbackInfo ci) {
        if (window != minecraft.getWindow().getWindow()) {
            return;
        }
        if (AtlasItemsClient.isPopupOpen()) {
            xpos = x;
            ypos = y;
            ignoreFirstMove = false;
            ci.cancel();
        }
    }
}
