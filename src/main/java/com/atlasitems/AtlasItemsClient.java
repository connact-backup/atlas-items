package com.atlasitems;

import java.util.IdentityHashMap;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.atlasitems.ui.ItemBrowserOverlay;
import com.atlasitems.ui.SettingsScreen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.GameType;

public class AtlasItemsClient implements ClientModInitializer {
    private static final Map<Screen, ItemBrowserOverlay> OVERLAYS = new IdentityHashMap<>();
    private static final Map<Screen, Event<ScreenEvents.AfterRender>> EVENT_GENERATIONS = new IdentityHashMap<>();
    private static boolean renderingPopup;
    private static boolean renderingOverlayTooltip;
    private static KeyMapping togglePanelKey;

    @Override
    public void onInitializeClient() {
        togglePanelKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.atlasitems.toggle_panel",
                GLFW.GLFW_KEY_P,
                "key.categories.atlasitems"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = false;
            while (togglePanelKey != null && togglePanelKey.consumeClick()) {
                pressed = true;
            }
            if (pressed && client.screen == null && client.player != null) {
                togglePanel(client);
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
                return;
            }
            ItemBrowserOverlay overlay = OVERLAYS.get(screen);
            if (overlay == null) {
                overlay = new ItemBrowserOverlay(client, containerScreen);
                OVERLAYS.put(screen, overlay);
            }
            Event<ScreenEvents.AfterRender> generation = ScreenEvents.afterRender(screen);
            if (EVENT_GENERATIONS.get(screen) == generation) {
                return;
            }
            EVENT_GENERATIONS.put(screen, generation);
            registerEvents(screen, overlay);
        });
    }

    private static void registerEvents(Screen screen, ItemBrowserOverlay overlay) {
        ScreenEvents.beforeRender(screen).register((scr, gui, mouseX, mouseY, tickDelta) ->
                overlay.beforeRender());
        ScreenEvents.afterRender(screen).register((scr, gui, mouseX, mouseY, tickDelta) ->
                overlay.render(gui, mouseX, mouseY, tickDelta));
        ScreenMouseEvents.allowMouseClick(screen).register((scr, mouseX, mouseY, button) ->
                !overlay.clicked(mouseX, mouseY, button));
        ScreenMouseEvents.allowMouseRelease(screen).register((scr, mouseX, mouseY, button) ->
                !overlay.released(mouseX, mouseY, button));
        ScreenMouseEvents.allowMouseScroll(screen).register((scr, mouseX, mouseY, horizontal, vertical) ->
                !overlay.scrolled(mouseX, mouseY, horizontal, vertical));
        ScreenKeyboardEvents.allowKeyPress(screen).register((scr, key, scancode, modifiers) ->
                !overlay.keyPressed(key, scancode, modifiers));
        ScreenEvents.remove(screen).register(scr -> {
            overlay.onScreenClosed();
            OVERLAYS.remove(scr);
            EVENT_GENERATIONS.remove(scr);
        });
    }

    public static ItemBrowserOverlay getOverlay(Screen screen) {
        return screen == null ? null : OVERLAYS.get(screen);
    }

    public static boolean matchesTogglePanelKey(int key, int scancode) {
        return togglePanelKey != null && togglePanelKey.matches(key, scancode);
    }

    public static boolean matchesTogglePanelMouse(int button) {
        return togglePanelKey != null && togglePanelKey.matchesMouse(button);
    }

    public static GameType currentGameType(Minecraft mc) {
        if (mc == null) {
            return null;
        }
        if (mc.gameMode != null) {
            try {
                GameType mode = mc.gameMode.getPlayerMode();
                if (mode != null) {
                    return mode;
                }
            } catch (Throwable ignored) {
            }
        }
        if (mc.player != null) {
            if (mc.player.isCreative()) {
                return GameType.CREATIVE;
            }
            if (mc.player.isSpectator()) {
                return GameType.SPECTATOR;
            }
            return GameType.SURVIVAL;
        }
        return null;
    }

    public static boolean isNetworkGame(Minecraft mc) {
        if (mc == null || mc.player == null || mc.getConnection() == null) {
            return false;
        }
        if (!mc.hasSingleplayerServer()) {
            return true;
        }
        return mc.getSingleplayerServer() != null && mc.getSingleplayerServer().isPublished();
    }

    public static boolean hasCommandPermission(Minecraft mc) {
        return mc != null && mc.player != null && mc.player.hasPermissions(2);
    }

    public static void togglePanel(Minecraft mc) {
        if (mc == null) {
            return;
        }
        ModSettings.get().togglePanel(currentGameType(mc));
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    public static boolean isPopupOpen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.screen == null) {
            return false;
        }
        ItemBrowserOverlay overlay = OVERLAYS.get(mc.screen);
        return overlay != null && overlay.hasPopup();
    }

    public static boolean isRenderingPopup() {
        return renderingPopup;
    }

    public static int relocateEffectsX(Screen screen, int vanillaX) {
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return vanillaX;
        }
        ItemBrowserOverlay overlay = OVERLAYS.get(screen);
        return overlay == null ? vanillaX : overlay.effectsColumnX(vanillaX);
    }

    public static int adjustEffectsWidth(Screen screen, int availableWidth) {
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return availableWidth;
        }
        ItemBrowserOverlay overlay = OVERLAYS.get(screen);
        return overlay == null ? availableWidth : overlay.effectsAvailableWidth(availableWidth);
    }

    public static void setRenderingPopup(boolean value) {
        renderingPopup = value;
    }

    public static boolean isRenderingOverlayTooltip() {
        return renderingOverlayTooltip;
    }

    public static void setRenderingOverlayTooltip(boolean value) {
        renderingOverlayTooltip = value;
    }

    public static boolean renderOnTop() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getOverlay() != null) {
            return false;
        }
        Screen screen = mc.screen;
        if (screen instanceof SettingsScreen settings) {
            return settings.renderDropdownOnTop();
        }
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return false;
        }
        ItemBrowserOverlay overlay = OVERLAYS.get(screen);
        return overlay != null && overlay.renderPopupOnTop();
    }
}
