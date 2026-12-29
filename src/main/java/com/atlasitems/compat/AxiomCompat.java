package com.atlasitems.compat;

import java.util.WeakHashMap;

import com.atlasitems.mixin.AbstractContainerScreenAccessor;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

public final class AxiomCompat {
    private static final boolean AXIOM_LOADED = FabricLoader.getInstance().isModLoaded("axiom");
    private static final String AXIOM_BUTTON_CLASS = "com.moulberry.axiom.screen.CustomCreativeTabButton";
    private static final int DEFAULT_BUTTON_GAP = 10;
    private static final WeakHashMap<AbstractWidget, Integer> HOME_X = new WeakHashMap<>();

    private AxiomCompat() {
    }

    public static final class Result {
        public static final Result NONE = new Result(false, 0, 0);

        public final boolean present;
        public final int left;
        public final int right;

        private Result(boolean present, int left, int right) {
            this.present = present;
            this.left = left;
            this.right = right;
        }
    }

    public static Result sync(AbstractContainerScreen<?> screen, boolean relocateToRight) {
        if (!AXIOM_LOADED || !(screen instanceof CreativeModeInventoryScreen creative)) {
            return Result.NONE;
        }
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) creative;
        int leftPos = acc.getLeftPos();
        int imageWidth = acc.getImageWidth();
        boolean found = false;
        int minX = Integer.MAX_VALUE;
        int maxRight = Integer.MIN_VALUE;
        for (GuiEventListener child : creative.children()) {
            if (!(child instanceof AbstractWidget widget)
                    || !AXIOM_BUTTON_CLASS.equals(widget.getClass().getName())) {
                continue;
            }
            found = true;
            int homeX = HOME_X.computeIfAbsent(widget, AbstractWidget::getX);
            int gap = leftPos - (homeX + widget.getWidth());
            if (gap < 0 || gap > 64) {
                gap = DEFAULT_BUTTON_GAP;
            }
            int targetX = relocateToRight ? leftPos + imageWidth + gap : homeX;
            if (widget.getX() != targetX) {
                widget.setX(targetX);
            }
            minX = Math.min(minX, targetX);
            maxRight = Math.max(maxRight, targetX + widget.getWidth());
        }
        return found ? new Result(true, minX, maxRight) : Result.NONE;
    }
}
