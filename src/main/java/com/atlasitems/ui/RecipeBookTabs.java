package com.atlasitems.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;

final class RecipeBookTabs {
    private RecipeBookTabs() {
    }

    static boolean isRecipeBookOpen(Screen screen) {
        if (screen instanceof RecipeUpdateListener listener) {
            RecipeBookComponent component = listener.getRecipeBookComponent();
            return component != null && component.isVisible();
        }
        return false;
    }
}
