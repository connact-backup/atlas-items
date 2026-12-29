package com.atlasitems.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.atlasitems.catalog.RecipeIndex;
import com.atlasitems.catalog.RecipeIndex.IngredientView;
import com.atlasitems.catalog.RecipeIndex.Layout;
import com.atlasitems.catalog.RecipeIndex.RecipeView;
import com.atlasitems.catalog.RecipeStations;
import com.atlasitems.mixin.AbstractContainerScreenAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

final class RecipePopup {
    private static final int PAD = 9;
    private static final int CORNER_PAD = 4;
    private static final int TOP_PAD = 4;
    private static final int SLOT = 18;
    private static final int STEP = 18;
    private static final int TITLE_H = 16;
    private static final float MIN_TEXT_SCALE = 0.05F;
    private static final float STATION_CAPTION_SCALE = 0.75F;
    private static final int STATION_CAPTION_RAISE = 2;
    private static final int STATION_CAPTION_H = 9;
    private static final int STATION_H = 20;
    private static final int FOOTER_H = 14;
    private static final long CYCLE_MS = 1000L;

    private final Minecraft mc;
    private final Screen screen;
    private ItemStack target;
    private List<RecipeView> recipes;
    private final Deque<HistoryEntry> history = new ArrayDeque<>();
    private boolean closed;
    private int page;

    private int px;
    private int py;
    private int pw;
    private int ph;
    private int innerW;
    private int titleTop;
    private int bodyTop;
    private int diagramTop;
    private int stationCaptionTop;
    private int stationSlotTop;
    private int footerTop;
    private boolean showStation;
    private boolean showStationCaption;
    private boolean showFooter;
    private RecipeStations.Station station;
    private Rect closeRect = new Rect(0, 0, 0, 0);
    private Rect backRect = new Rect(0, 0, 0, 0);
    private Rect prevRect = new Rect(0, 0, 0, 0);
    private Rect nextRect = new Rect(0, 0, 0, 0);
    private int arrowX;
    private int arrowY;
    private boolean drawArrow;

    private final List<SlotInfo> slots = new ArrayList<>();

    private static final class SlotInfo {
        final int x;
        final int y;
        final IngredientView ingredient;
        final boolean output;

        SlotInfo(int x, int y, IngredientView ingredient, boolean output) {
            this.x = x;
            this.y = y;
            this.ingredient = ingredient;
            this.output = output;
        }
    }

    private static final class HistoryEntry {
        final ItemStack target;
        final List<RecipeView> recipes;
        final int page;

        HistoryEntry(ItemStack target, List<RecipeView> recipes, int page) {
            this.target = target;
            this.recipes = recipes;
            this.page = page;
        }
    }

    RecipePopup(Minecraft mc, Screen screen, ItemStack target, List<RecipeView> recipes) {
        this.mc = mc;
        this.screen = screen;
        this.target = target;
        this.recipes = List.copyOf(recipes);
        if (this.recipes.isEmpty()) {
            this.closed = true;
        }
    }

    boolean isClosed() {
        return closed;
    }

    void close() {
        closed = true;
    }

    boolean containsPoint(double mx, double my) {
        layout();
        return mx >= px && mx < px + pw && my >= py && my < py + ph;
    }

    private void changePage(int delta) {
        changePage(delta, true);
    }

    private void changePage(int delta, boolean sound) {
        int n = recipes.size();
        if (n <= 1) {
            return;
        }
        page = ((page + delta) % n + n) % n;
        if (sound) {
            Draw.click(mc);
        }
    }

    private void layout() {
        slots.clear();
        station = null;
        drawArrow = false;
        arrowX = 0;
        arrowY = 0;
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) screen;
        pw = Math.max(20, acc.getImageWidth());
        ph = Math.max(20, acc.getImageHeight());
        px = acc.getLeftPos();
        py = acc.getTopPos();
        innerW = Math.max(20, pw - PAD * 2);

        titleTop = py + TOP_PAD;
        bodyTop = titleTop + TITLE_H;
        backRect = history.isEmpty() ? new Rect(0, 0, 0, 0)
                : new Rect(px + CORNER_PAD, py + CORNER_PAD, 16, 16);
        closeRect = new Rect(px + pw - CORNER_PAD - 16, py + CORNER_PAD, 16, 16);

        if (recipes.isEmpty()) {
            page = 0;
            showStation = false;
            showStationCaption = false;
            showFooter = false;
            diagramTop = bodyTop + 4;
            stationCaptionTop = diagramTop + STEP * 3 + 6;
            stationSlotTop = stationCaptionTop + STATION_CAPTION_H;
            footerTop = stationSlotTop + STATION_H + 6;
            prevRect = new Rect(0, 0, 0, 0);
            nextRect = new Rect(0, 0, 0, 0);
            return;
        }

        page = Mth.clamp(page, 0, recipes.size() - 1);
        RecipeView view = recipes.get(page);
        station = RecipeStations.find(view);
        showStation = station != null;
        showFooter = recipes.size() > 1;

        boolean compact = ph < 140;
        int pad = compact ? 6 : PAD;
        int stationFooterGap = compact ? 3 : 6;
        int bottom = py + ph - pad;
        footerTop = showFooter ? bottom - FOOTER_H : bottom;
        if (showFooter) {
            prevRect = new Rect(px + PAD, footerTop, 20, FOOTER_H);
            nextRect = new Rect(px + pw - PAD - 20, footerTop, 20, FOOTER_H);
        } else {
            prevRect = new Rect(0, 0, 0, 0);
            nextRect = new Rect(0, 0, 0, 0);
        }
        if (showStation) {
            int stationBottom = showFooter ? footerTop - stationFooterGap : bottom;
            stationSlotTop = stationBottom - STATION_H;
            stationCaptionTop = stationSlotTop - STATION_CAPTION_H;
        } else {
            stationCaptionTop = 0;
            stationSlotTop = 0;
        }

        int diagramMin = bodyTop + 2;
        int captionDiagramMax = stationCaptionTop - 4 - STEP * 3;
        showStationCaption = showStation && captionDiagramMax >= diagramMin;
        int diagramCeiling = showStation
                ? (showStationCaption ? stationCaptionTop - 4 : stationSlotTop - 2)
                : (showFooter ? footerTop - 4 : bottom - 4);
        int diagramMax = diagramCeiling - STEP * 3;
        diagramTop = diagramMax <= diagramMin ? diagramMin : diagramMin + (diagramMax - diagramMin) / 2;
        populateDiagram(view);
    }

    private void populateDiagram(RecipeView view) {
        Layout layout = displayLayout(view);
        int arrowW = 22;
        int arrowH = 16;
        int gap = 6;
        switch (layout) {
            case SHAPED, GRID -> {
                int gridW = STEP * 3;
                int total = gridW + gap + arrowW + gap + SLOT;
                int left = px + (pw - total) / 2;
                int top = diagramTop;
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        slots.add(new SlotInfo(left + c * STEP, top + r * STEP,
                                ingredientAt(view, r, c), false));
                    }
                }
                arrowX = left + gridW + gap;
                arrowY = top + (STEP * 3 - arrowH) / 2;
                drawArrow = true;
                int outX = arrowX + arrowW + gap;
                int outY = top + (STEP * 3 - SLOT) / 2;
                slots.add(new SlotInfo(outX, outY, null, true));
            }
            case COMPACT -> {
                List<IngredientView> shown = new ArrayList<>();
                for (IngredientView ing : view.cells) {
                    if (ing != null && !ing.isEmpty()) {
                        shown.add(ing);
                    }
                }
                int count = shown.size();
                if (count == 0) {
                    int outX = px + (pw - SLOT) / 2;
                    int outY = diagramTop + (STEP * 3 - SLOT) / 2;
                    slots.add(new SlotInfo(outX, outY, null, true));
                    break;
                }
                int cols = count <= 4 ? count : 3;
                int rows = (count + cols - 1) / cols;
                int inputW = cols * STEP;
                int total = inputW + gap + arrowW + gap + SLOT;
                int left = px + (pw - total) / 2;
                int blockH = rows * STEP;
                int top = diagramTop + (STEP * 3 - blockH) / 2;
                for (int i = 0; i < count; i++) {
                    int col = i % cols;
                    int row = i / cols;
                    slots.add(new SlotInfo(left + col * STEP, top + row * STEP, shown.get(i), false));
                }
                arrowX = left + inputW + gap;
                arrowY = top + (blockH - arrowH) / 2;
                drawArrow = true;
                int outX = arrowX + arrowW + gap;
                int outY = top + (blockH - SLOT) / 2;
                slots.add(new SlotInfo(outX, outY, null, true));
            }
            case SINGLE -> {
                int total = SLOT + gap + arrowW + gap + SLOT;
                int left = px + (pw - total) / 2;
                int top = diagramTop + (STEP * 3 - SLOT) / 2;
                IngredientView ing = view.cells.isEmpty() ? IngredientView.EMPTY : view.cells.get(0);
                slots.add(new SlotInfo(left, top, ing, false));
                arrowX = left + SLOT + gap;
                arrowY = top + (SLOT - arrowH) / 2;
                drawArrow = true;
                slots.add(new SlotInfo(arrowX + arrowW + gap, top, null, true));
            }
            case SMITHING -> {
                int total = STEP * 3 + gap + arrowW + gap + SLOT;
                int left = px + (pw - total) / 2;
                int top = diagramTop + (STEP * 3 - SLOT) / 2;
                for (int i = 0; i < 3; i++) {
                    IngredientView ing = i < view.cells.size() ? view.cells.get(i) : IngredientView.EMPTY;
                    slots.add(new SlotInfo(left + i * STEP, top, ing, false));
                }
                arrowX = left + STEP * 3 + gap;
                arrowY = top + (SLOT - arrowH) / 2;
                drawArrow = true;
                slots.add(new SlotInfo(arrowX + arrowW + gap, top, null, true));
            }
            case NONE -> {
                int outX = px + (pw - SLOT) / 2;
                int outY = diagramTop + (STEP * 3 - SLOT) / 2;
                slots.add(new SlotInfo(outX, outY, null, true));
            }
        }
    }

    private static long cycleTick() {
        return System.currentTimeMillis() / CYCLE_MS;
    }

    private static int activeIndex(IngredientView ing, long tick) {
        int size = ing.items.size();
        return size <= 0 ? 0 : (int) (tick % size);
    }

    private static ItemStack activeStack(IngredientView ing, long tick) {
        return ing.items.get(activeIndex(ing, tick));
    }

    void render(GuiGraphics gui, int mouseX, int mouseY) {
        if (recipes.isEmpty()) {
            return;
        }
        layout();
        Font font = mc.font;
        Draw.Palette palette = Draw.palette();
        long tick = cycleTick();
        Draw.modalPanel(gui, px, py, pw, ph);

        RecipeView view = recipes.get(page);

        int titleX = px + PAD;
        if (!history.isEmpty()) {
            drawBackButton(gui, font, mouseX, mouseY);
            titleX = backRect.x + backRect.w + 4;
        }
        String title = target.getHoverName().getString();
        if (view.result.getCount() > 1) {
            title = title + " x" + view.result.getCount();
        }
        int maxTitleW = Math.max(10, closeRect.x - 4 - titleX);
        drawTitle(gui, font, title, titleX, titleTop, maxTitleW, palette.textPrimary);
        drawCloseButton(gui, font, mouseX, mouseY);

        drawDiagram(gui, view, tick, mouseX, mouseY);

        if (showStation && station != null) {
            if (showStationCaption) {
                drawStationCaption(gui, font, palette.textMuted);
            }
            Draw.slot(gui, px + PAD, stationSlotTop);
            gui.renderItem(station.icon, px + PAD + 1, stationSlotTop + 1);
            boolean hov = mouseIn(mouseX, mouseY, px + PAD, stationSlotTop, SLOT, SLOT);
            if (hov) {
                Draw.highlight(gui, px + PAD, stationSlotTop);
            }
            int textX = px + PAD + SLOT + 6;
            int textW = Math.max(20, px + pw - PAD - textX);
            if (station.modded) {
                drawFittedLine(gui, font, station.name.getString(), textX, stationSlotTop + 2,
                        textW, palette.textPrimary);
                drawFittedLine(gui, font, station.modName.getString(), textX, stationSlotTop + 11,
                        textW, palette.textMuted);
            } else {
                drawFittedLine(gui, font, station.name.getString(), textX, stationSlotTop + 6,
                        textW, palette.textPrimary);
            }
        }

        if (showFooter) {
            drawNavButton(gui, font, prevRect, "<", true, mouseX, mouseY);
            drawNavButton(gui, font, nextRect, ">", true, mouseX, mouseY);
            Component pageText = Component.translatable("atlasitems.recipe.page", page + 1, recipes.size());
            int pageX = px + pw / 2 - font.width(pageText) / 2;
            gui.drawString(font, pageText.getString(), pageX, footerTop + 3, palette.textPrimary, false);
        }

        List<Component> tip = null;
        for (int i = slots.size() - 1; i >= 0; i--) {
            SlotInfo s = slots.get(i);
            if (mouseIn(mouseX, mouseY, s.x, s.y, SLOT, SLOT)) {
                if (s.output || (s.ingredient != null && !s.ingredient.isEmpty())) {
                    tip = slotTooltip(s, view, tick);
                }
                break;
            }
        }
        if (tip == null && showStation && station != null
                && mouseIn(mouseX, mouseY, px + PAD, stationSlotTop, SLOT, SLOT)) {
            tip = new ArrayList<>();
            tip.add(station.name.copy().withStyle(ChatFormatting.WHITE));
            if (station.modded) {
                tip.add(station.modName.copy().withStyle(ChatFormatting.GRAY));
            }
        }
        if (tip == null) {
            if (!history.isEmpty() && backRect.contains(mouseX, mouseY)) {
                tip = List.<Component>of(Component.translatable("atlasitems.recipe.back"));
            } else if (showFooter && prevRect.contains(mouseX, mouseY)) {
                tip = List.<Component>of(Component.translatable("atlasitems.recipe.prev"));
            } else if (showFooter && nextRect.contains(mouseX, mouseY)) {
                tip = List.<Component>of(Component.translatable("atlasitems.recipe.next"));
            } else if (closeRect.contains(mouseX, mouseY)) {
                tip = List.<Component>of(Component.translatable("atlasitems.recipe.close"));
            }
        }
        if (tip != null && !tip.isEmpty()) {
            gui.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private void drawStationCaption(GuiGraphics gui, Font font, int color) {
        String caption = Component.translatable("atlasitems.recipe.station").getString();
        gui.pose().pushPose();
        gui.pose().translate(px + PAD, stationCaptionTop - STATION_CAPTION_RAISE, 0.0F);
        gui.pose().scale(STATION_CAPTION_SCALE, STATION_CAPTION_SCALE, 1.0F);
        gui.drawString(font, caption, 0, 0, color, false);
        gui.pose().popPose();
    }

    private void drawTitle(GuiGraphics gui, Font font, String text, int x, int y, int maxW, int color) {
        float scale = fitScale(font, text, maxW);
        float drawY = y + (TITLE_H - font.lineHeight * scale) / 2.0F;
        drawScaled(gui, font, text, x, drawY, scale, color);
    }

    private static void drawFittedLine(GuiGraphics gui, Font font, String text, int x, int y, int maxW,
            int color) {
        float scale = fitScale(font, text, maxW);
        float drawY = y + (font.lineHeight - font.lineHeight * scale) / 2.0F;
        drawScaled(gui, font, text, x, drawY, scale, color);
    }

    private static float fitScale(Font font, String text, int maxW) {
        int fullW = font.width(text);
        if (fullW <= maxW) {
            return 1.0F;
        }
        return Math.max(MIN_TEXT_SCALE, maxW / (float) fullW);
    }

    private static void drawScaled(GuiGraphics gui, Font font, String text, float x, float y, float scale,
            int color) {
        if (scale >= 1.0F) {
            gui.drawString(font, text, Math.round(x), Math.round(y), color, false);
            return;
        }
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0.0F);
        gui.pose().scale(scale, scale, 1.0F);
        gui.drawString(font, text, 0, 0, color, false);
        gui.pose().popPose();
    }

    private void drawBackButton(GuiGraphics gui, Font font, int mouseX, int mouseY) {
        Draw.Palette palette = Draw.palette();
        boolean hov = backRect.contains(mouseX, mouseY);
        Draw.button(gui, backRect.x, backRect.y, backRect.w, backRect.h, hov, true);
        gui.drawCenteredString(font, "<", backRect.x + backRect.w / 2,
                backRect.y + (backRect.h - 8) / 2, palette.buttonText);
    }

    private void drawCloseButton(GuiGraphics gui, Font font, int mouseX, int mouseY) {
        Draw.Palette palette = Draw.palette();
        boolean hov = closeRect.contains(mouseX, mouseY);
        Draw.button(gui, closeRect.x, closeRect.y, closeRect.w, closeRect.h, hov, true);
        gui.drawCenteredString(font, "x", closeRect.x + closeRect.w / 2,
                closeRect.y + (closeRect.h - 8) / 2, palette.buttonText);
    }

    private void drawNavButton(GuiGraphics gui, Font font, Rect r, String glyph, boolean enabled,
            int mouseX, int mouseY) {
        Draw.Palette palette = Draw.palette();
        boolean hov = enabled && r.contains(mouseX, mouseY);
        Draw.button(gui, r.x, r.y, r.w, r.h, hov, enabled);
        int color = enabled ? palette.buttonText : palette.buttonTextDisabled;
        gui.drawCenteredString(font, glyph, r.x + r.w / 2, r.y + (r.h - 8) / 2, color);
    }

    private Layout displayLayout(RecipeView view) {
        if (view.layout == Layout.SHAPED || view.layout == Layout.GRID) {
            return view.layout;
        }
        if (view.layout == Layout.SMITHING) {
            return Layout.SMITHING;
        }
        if (view.type == RecipeType.CRAFTING || station == null) {
            return Layout.GRID;
        }
        if (view.layout == Layout.COMPACT) {
            return Layout.COMPACT;
        }
        return view.layout;
    }

    private void drawDiagram(GuiGraphics gui, RecipeView view, long tick, int mouseX, int mouseY) {
        if (drawArrow) {
            Draw.recipeArrow(gui, arrowX, arrowY);
        }
        for (SlotInfo s : slots) {
            if (s.output) {
                drawOutputSlot(gui, view, s.x, s.y, mouseX, mouseY);
            } else {
                drawIngredientSlot(gui, s.x, s.y, s.ingredient, tick, mouseX, mouseY);
            }
        }
    }

    private static IngredientView ingredientAt(RecipeView view, int row, int col) {
        int target = row * 3 + col;
        int count = view.cells.size();
        if (count == 0) {
            return IngredientView.EMPTY;
        }
        if (view.layout == Layout.SHAPED) {
            int gw = Math.max(1, Math.min(3, view.gridWidth));
            int gh = Math.max(1, Math.min(3, view.gridHeight));
            int shapedCount = Math.min(count, gw * gh);
            for (int i = 0; i < shapedCount; i++) {
                if (jeiCraftingIndex(i, gw, gh) == target) {
                    return view.cells.get(i);
                }
            }
            return IngredientView.EMPTY;
        }
        int dim = shapelessSize(count);
        int gridCount = Math.min(count, dim * dim);
        for (int i = 0; i < gridCount; i++) {
            if (jeiCraftingIndex(i, dim, dim) == target) {
                return view.cells.get(i);
            }
        }
        return IngredientView.EMPTY;
    }

    private static int shapelessSize(int ingredientCount) {
        if (ingredientCount > 4) {
            return 3;
        }
        if (ingredientCount > 1) {
            return 2;
        }
        return 1;
    }

    private static int jeiCraftingIndex(int index, int width, int height) {
        if (width == 1) {
            if (height == 3 || height == 2) {
                return index * 3 + 1;
            }
            return 4;
        }
        if (height == 1) {
            return index + 3;
        }
        if (width == 2) {
            int result = index;
            if (index > 1) {
                result++;
            }
            if (index > 3) {
                result++;
            }
            return result;
        }
        if (height == 2) {
            return index + 3;
        }
        return index;
    }

    private void drawIngredientSlot(GuiGraphics gui, int x, int y, IngredientView ing, long tick,
            int mouseX, int mouseY) {
        boolean hov = mouseIn(mouseX, mouseY, x, y, SLOT, SLOT);
        Draw.slot(gui, x, y);
        if (ing != null && !ing.isEmpty()) {
            gui.renderItem(activeStack(ing, tick), x + 1, y + 1);
            if (ing.items.size() > 1) {
                gui.pose().pushPose();
                gui.pose().translate(0.0F, 0.0F, 200.0F);
                Draw.plusBadge(gui, x + 11, y + 1);
                gui.pose().popPose();
            }
        }
        if (hov) {
            Draw.highlight(gui, x, y);
        }
    }

    private void drawOutputSlot(GuiGraphics gui, RecipeView view, int x, int y, int mouseX, int mouseY) {
        boolean hov = mouseIn(mouseX, mouseY, x, y, SLOT, SLOT);
        Draw.slot(gui, x, y);
        gui.renderItem(view.result, x + 1, y + 1);
        gui.renderItemDecorations(mc.font, view.result, x + 1, y + 1);
        if (hov) {
            Draw.highlight(gui, x, y);
        }
    }

    private List<Component> slotTooltip(SlotInfo s, RecipeView view, long tick) {
        List<Component> lines = new ArrayList<>();
        if (s.output) {
            MutableComponent name = view.result.getHoverName().copy();
            if (view.result.getCount() > 1) {
                name.append(" x" + view.result.getCount());
            }
            lines.add(name);
            return lines;
        }
        IngredientView ing = s.ingredient;
        if (ing == null || ing.isEmpty()) {
            return lines;
        }
        ItemStack active = activeStack(ing, tick);
        if (ing.items.size() == 1) {
            lines.add(active.getHoverName().copy().withStyle(ChatFormatting.WHITE));
            return lines;
        }
        lines.add(Component.translatable("atlasitems.recipe.ingredient.any").withStyle(ChatFormatting.GOLD));
        lines.add(active.getHoverName().copy().withStyle(ChatFormatting.WHITE));
        return lines;
    }

    private static boolean mouseIn(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }


    boolean mouseClicked(double mx, double my, int button) {
        layout();
        boolean insidePanel = mx >= px && mx < px + pw && my >= py && my < py + ph;
        if (!insidePanel) {
            closed = true;
            Draw.click(mc);
            return true;
        }
        if (!history.isEmpty() && backRect.contains(mx, my)) {
            if (button == 0) {
                goBack();
            }
            return true;
        }
        if (closeRect.contains(mx, my)) {
            closed = true;
            Draw.click(mc);
            return true;
        }
        if (button == 0 && recipes.size() > 1) {
            if (prevRect.contains(mx, my)) {
                changePage(-1);
                return true;
            }
            if (nextRect.contains(mx, my)) {
                changePage(1);
                return true;
            }
        }
        if (button == 0) {
            for (int i = slots.size() - 1; i >= 0; i--) {
                SlotInfo s = slots.get(i);
                if (mouseIn(mx, my, s.x, s.y, SLOT, SLOT)) {
                    if (!s.output && s.ingredient != null && !s.ingredient.isEmpty()) {
                        openIngredient(s.ingredient);
                    }
                    return true;
                }
            }
        }
        return true;
    }

    private void openIngredient(IngredientView ing) {
        ItemStack chosen = activeStack(ing, cycleTick());
        List<RecipeView> next = RecipeIndex.get(mc.level).recipesFor(chosen.getItem());
        if (next.isEmpty()) {
            return;
        }
        history.push(new HistoryEntry(target, recipes, page));
        target = chosen.copy();
        target.setCount(1);
        recipes = List.copyOf(next);
        page = 0;
        layout();
        Draw.click(mc);
    }

    private void goBack() {
        if (history.isEmpty()) {
            return;
        }
        HistoryEntry prev = history.pop();
        target = prev.target;
        recipes = prev.recipes;
        page = prev.page;
        layout();
        Draw.click(mc);
    }

    void mouseScrolled(double mx, double my, double vertical) {
        layout();
        if (recipes.size() <= 1 || vertical == 0) {
            return;
        }
        changePage(vertical > 0 ? -1 : 1, false);
    }

    void keyPressed(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || mc.options.keyInventory.matches(key, scancode)) {
            closed = true;
            Draw.click(mc);
        } else if (recipes.size() > 1 && key == GLFW.GLFW_KEY_LEFT) {
            changePage(-1);
        } else if (recipes.size() > 1 && key == GLFW.GLFW_KEY_RIGHT) {
            changePage(1);
        }
    }
}
