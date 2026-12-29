package com.atlasitems.compat;

import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class InventoryManagementCompat {
    private static final boolean INVENTORY_MANAGEMENT_LOADED =
            FabricLoader.getInstance().isModLoaded("inventorymanagement");
    private static final String BUTTON_CLASS =
            "me.roundaround.inventorymanagement.client.gui.InventoryManagementButton";
    private static final ClassValue<Boolean> IS_BUTTON = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                if (BUTTON_CLASS.equals(current.getName())) {
                    return Boolean.TRUE;
                }
            }
            return Boolean.FALSE;
        }
    };

    private InventoryManagementCompat() {
    }

    public static void sync(AbstractContainerScreen<?> screen, boolean hide, Set<AbstractWidget> hidden) {
        if (!INVENTORY_MANAGEMENT_LOADED) {
            return;
        }
        if (hide) {
            for (GuiEventListener child : screen.children()) {
                if (child instanceof AbstractWidget widget && IS_BUTTON.get(widget.getClass())
                        && widget.visible) {
                    widget.visible = false;
                    hidden.add(widget);
                }
            }
            return;
        }
        if (hidden.isEmpty()) {
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && hidden.contains(widget)) {
                widget.visible = true;
            }
        }
        hidden.clear();
    }
}
