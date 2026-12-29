package com.atlasitems.ui;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.atlasitems.ModSettings;
import com.atlasitems.catalog.ItemCatalog;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class SettingsScreen extends Screen {
    private static final int ROW_H = 28;
    private static final int ROW_COUNT = 7;
    private static final int CTRL_H = 18;
    private static final int BTN_GAP = 4;
    private static final int MIN_COLUMNS = ModSettings.MIN_GRID_COLUMNS;
    private static final int MAX_COLUMNS = ModSettings.MAX_GRID_COLUMNS;
    private static final int MODS_ROW_H = 16;
    private static final int MODS_HEADER_ROWS = 2;
    private static final int MODS_SEP_H = 7;
    private static final int MENU_PAD = 3;
    private static final int TRACK_W = 8;

    private enum Dropdown {
        NONE,
        MODS,
        PANEL_MODE,
        THEME
    }

    private final Screen parent;
    private final ModSettings settings = ModSettings.get();
    private final ItemCatalog.Tab minecraftTab;
    private final List<ItemCatalog.Tab> displayTabs = new ArrayList<>();

    private Dropdown dropdown = Dropdown.NONE;
    private int modScroll;
    private boolean modsScrollbarDragging;
    private double modsScrollGrab;
    private boolean sliderDragging;
    private GuiGraphics deferredGui;
    private int deferredMouseX;
    private int deferredMouseY;

    private static final class Layout {
        int panelX;
        int panelY;
        int panelW;
        int panelH;
        int colX;
        int colW;
        Rect closeBtn;
        Rect leftBtn;
        Rect rightBtn;
        Rect panelModeBtn;
        Rect panelModeMenu;
        Rect themeMenu;
        Rect modsBtn;
        Rect themeBtn;
        Rect sliderHit;
        Rect extraHit;
        Rect presetsHit;
        int sideY;
        int panelModeY;
        int modsY;
        int columnsY;
        int themeY;
        int extraY;
        int presetsY;
        int sliderTrackX;
        int sliderTrackY;
        int sliderTrackW;
        int sliderKnobW;
        int sliderKnobH;
        int sliderValueX;
        int sliderValueW;
        Rect modsMenu;
        int modsListTop;
        int modsListBottom;
        int modsSepY;
        int modsModsTop;
        int modsVisibleRows;
        int modsMaxScroll;
        int modsScrollRows;
    }

    SettingsScreen(Screen parent) {
        super(Component.translatable("atlasitems.settings.title"));
        this.parent = parent;
        ItemCatalog.Catalog catalog = ItemCatalog.get();
        this.minecraftTab = catalog.minecraftTab;
        displayTabs.add(catalog.allTab);
        displayTabs.add(catalog.minecraftTab);
        for (ItemCatalog.Tab tab : catalog.tabs) {
            if (tab.isAll || tab == catalog.minecraftTab) {
                continue;
            }
            displayTabs.add(tab);
        }
    }

    private Layout computeLayout() {
        Layout l = new Layout();
        int margin = Math.min(8, Math.max(2, Math.min(width, height) / 20));
        l.panelX = margin;
        l.panelY = margin;
        l.panelW = Math.max(120, width - margin * 2);
        l.panelH = Math.max(100, height - margin * 2);
        l.colW = Math.min(400, Math.max(120, l.panelW - 24));
        l.colX = l.panelX + (l.panelW - l.colW) / 2;
        l.closeBtn = new Rect(l.panelX + l.panelW - 4 - 16, l.panelY + 4, 16, 16);

        int rowsTop = l.panelY + 34;
        int rowsBottom = l.panelY + l.panelH - 8;
        int rowH = ROW_H;
        if (rowsTop + ROW_COUNT * rowH > rowsBottom) {
            rowH = Math.max(18, (rowsBottom - rowsTop) / ROW_COUNT);
        }
        int labelW = Math.min(130, Math.max(70, l.colW * 2 / 5));
        int ctrlX = l.colX + labelW;
        int ctrlRight = l.colX + l.colW;
        int ctrlW = Math.max(48, ctrlRight - ctrlX);

        l.sideY = rowsTop + (rowH - CTRL_H) / 2;
        l.panelModeY = rowsTop + rowH + (rowH - CTRL_H) / 2;
        l.modsY = rowsTop + rowH * 2 + (rowH - CTRL_H) / 2;
        l.columnsY = rowsTop + rowH * 3 + (rowH - CTRL_H) / 2;
        l.themeY = rowsTop + rowH * 4 + (rowH - CTRL_H) / 2;
        l.extraY = rowsTop + rowH * 5 + (rowH - CTRL_H) / 2;
        l.presetsY = rowsTop + rowH * 6 + (rowH - CTRL_H) / 2;

        int segW = Math.max(18, (ctrlW - BTN_GAP) / 2);
        l.leftBtn = new Rect(ctrlX, l.sideY, segW, CTRL_H);
        l.rightBtn = new Rect(l.leftBtn.x + segW + BTN_GAP, l.sideY, ctrlW - segW - BTN_GAP, CTRL_H);

        l.panelModeBtn = new Rect(ctrlX, l.panelModeY, ctrlW, CTRL_H);
        l.modsBtn = new Rect(ctrlX, l.modsY, ctrlW, CTRL_H);
        l.themeBtn = new Rect(ctrlX, l.themeY, ctrlW, CTRL_H);

        l.extraHit = new Rect(ctrlX, l.extraY, ctrlW, CTRL_H);
        l.presetsHit = new Rect(ctrlX, l.presetsY, ctrlW, CTRL_H);

        int valueW = Math.min(42, Math.max(24, ctrlW / 3));
        l.sliderValueW = valueW;
        l.sliderValueX = ctrlRight - valueW;
        l.sliderTrackX = ctrlX;
        l.sliderTrackW = Math.max(28, ctrlW - valueW - 6);
        int centerY = l.columnsY + CTRL_H / 2;
        l.sliderTrackY = centerY - 4;
        l.sliderKnobW = 10;
        l.sliderKnobH = 14;
        l.sliderHit = new Rect(l.sliderTrackX - 3, centerY - 9, l.sliderTrackW + 6, 18);

        int panelModeRows = ModSettings.PanelMode.values().length;
        int panelModeMenuH = MENU_PAD * 2 + panelModeRows * MODS_ROW_H;
        int panelMenuY = l.panelModeBtn.bottom() + 2;
        int panelMaxBelow = l.panelY + l.panelH - 8 - panelMenuY;
        int panelMaxAbove = l.panelModeBtn.y - 2 - (l.panelY + 8);
        if (panelMaxBelow < panelModeMenuH && panelMaxAbove >= panelModeMenuH) {
            panelMenuY = l.panelModeBtn.y - 2 - panelModeMenuH;
        }
        int panelMinY = l.panelY + 8;
        int panelMaxY = Math.max(panelMinY, l.panelY + l.panelH - 8 - panelModeMenuH);
        panelMenuY = Mth.clamp(panelMenuY, panelMinY, panelMaxY);
        l.panelModeMenu = new Rect(ctrlX, panelMenuY, ctrlW, panelModeMenuH);

        int themeRows = ModSettings.Theme.values().length;
        int themeMenuH = MENU_PAD * 2 + themeRows * MODS_ROW_H;
        int themeMenuY = l.themeBtn.bottom() + 2;
        int themeMaxBelow = l.panelY + l.panelH - 8 - themeMenuY;
        int themeMaxAbove = l.themeBtn.y - 2 - (l.panelY + 8);
        if (themeMaxBelow < themeMenuH && themeMaxAbove >= themeMenuH) {
            themeMenuY = l.themeBtn.y - 2 - themeMenuH;
        }
        int themeMinY = l.panelY + 8;
        int themeMaxY = Math.max(themeMinY, l.panelY + l.panelH - 8 - themeMenuH);
        themeMenuY = Mth.clamp(themeMenuY, themeMinY, themeMaxY);
        l.themeMenu = new Rect(ctrlX, themeMenuY, ctrlW, themeMenuH);

        int modsScrollRows = Math.max(0, displayTabs.size() - MODS_HEADER_ROWS);
        int modsMenuW = ctrlW;
        int modsContentH = MODS_HEADER_ROWS * MODS_ROW_H
                + (modsScrollRows > 0 ? MODS_SEP_H + modsScrollRows * MODS_ROW_H : 0);
        int desiredModsH = Math.min(210, modsContentH + MENU_PAD * 2);
        int belowY = l.modsBtn.bottom() + 2;
        int maxBelow = Math.max(0, l.panelY + l.panelH - 8 - belowY);
        int maxAbove = Math.max(0, l.modsBtn.y - 2 - (l.panelY + 8));
        int modsMenuH = Math.min(desiredModsH, maxBelow);
        int modsMenuY = belowY;
        if (modsMenuH < Math.min(desiredModsH, 96) && maxAbove > modsMenuH) {
            modsMenuH = Math.min(desiredModsH, maxAbove);
            modsMenuY = l.modsBtn.y - 2 - modsMenuH;
        }
        int minMenuH = MENU_PAD * 2 + MODS_HEADER_ROWS * MODS_ROW_H
                + (modsScrollRows > 0 ? MODS_SEP_H + MODS_ROW_H : 0);
        modsMenuH = Math.max(minMenuH, modsMenuH);
        l.modsMenu = new Rect(ctrlX, modsMenuY, modsMenuW, modsMenuH);
        l.modsListTop = modsMenuY + MENU_PAD;
        l.modsListBottom = modsMenuY + modsMenuH - MENU_PAD;
        l.modsSepY = l.modsListTop + MODS_HEADER_ROWS * MODS_ROW_H;
        l.modsModsTop = l.modsSepY + (modsScrollRows > 0 ? MODS_SEP_H : 0);
        l.modsVisibleRows = modsScrollRows > 0
                ? Math.max(0, (l.modsListBottom - l.modsModsTop) / MODS_ROW_H)
                : 0;
        l.modsMaxScroll = Math.max(0, modsScrollRows - l.modsVisibleRows);
        l.modsScrollRows = modsScrollRows;
        modScroll = Mth.clamp(modScroll, 0, l.modsMaxScroll);
        return l;
    }

    private static String panelModeKey(ModSettings.PanelMode mode) {
        return switch (mode) {
            case ALWAYS -> "atlasitems.settings.panel_mode.always";
            case CREATIVE_ONLY -> "atlasitems.settings.panel_mode.creative";
            case SURVIVAL_ONLY -> "atlasitems.settings.panel_mode.survival";
        };
    }

    private static String themeKey(ModSettings.Theme theme) {
        return switch (theme) {
            case STANDARD -> "atlasitems.settings.theme.standard";
            case TRANSPARENT -> "atlasitems.settings.theme.transparent";
        };
    }

    private Component modTabLabel(ItemCatalog.Tab tab) {
        if (tab == minecraftTab) {
            return Component.translatable("atlasitems.settings.mods.minecraft_tab");
        }
        if (tab.isAll) {
            return Component.translatable("atlasitems.settings.mods.all_tab");
        }
        return tab.name;
    }

    private static int modsRowRight(Layout l) {
        return l.modsMenu.right() - (l.modsMaxScroll > 0 ? 12 : 4);
    }

    private static int modsTrackX(Layout l) {
        return l.modsMenu.right() - 11;
    }

    private static int modsTrackH(Layout l) {
        return Math.max(0, l.modsListBottom - l.modsModsTop);
    }

    private static int modsThumbH(Layout l) {
        int sh = modsTrackH(l);
        int count = l.modsScrollRows;
        if (sh <= 0 || count <= 0) {
            return 0;
        }
        int th = (int) (sh * (l.modsVisibleRows / (float) count));
        return Math.min(sh, Math.max(12, th));
    }

    private int modsThumbY(Layout l, int thumbH) {
        int sh = modsTrackH(l);
        int range = Math.max(0, sh - thumbH);
        if (l.modsMaxScroll <= 0 || range <= 0) {
            return l.modsModsTop;
        }
        return l.modsModsTop + (int) Math.round(range * (modScroll / (double) l.modsMaxScroll));
    }

    private boolean inModsScrollbar(Layout l, double mx, double my) {
        int sx = modsTrackX(l);
        return l.modsMaxScroll > 0 && mx >= sx - 1 && mx <= sx + TRACK_W + 1
                && my >= l.modsModsTop && my < l.modsListBottom;
    }

    private void updateModsScrollFromMouse(Layout l, double mouseY) {
        int sh = modsTrackH(l);
        int th = modsThumbH(l);
        int range = sh - th;
        if (range <= 0 || l.modsMaxScroll <= 0) {
            modScroll = 0;
            return;
        }
        double t = (mouseY - modsScrollGrab - l.modsModsTop) / range;
        t = Mth.clamp(t, 0.0, 1.0);
        modScroll = (int) Math.round(t * l.modsMaxScroll);
    }

    private int maxAvailableColumns() {
        if (parent instanceof AbstractContainerScreen<?> container) {
            int fit = ItemBrowserOverlay.maxFitColumns(width, container, settings.isPanelLeft());
            return Mth.clamp(fit, MIN_COLUMNS, MAX_COLUMNS);
        }
        return MAX_COLUMNS;
    }

    private void updateSliderFromMouse(double mouseX, Layout l) {
        int maxAvailable = maxAvailableColumns();
        int travel = l.sliderTrackW - l.sliderKnobW;
        double t = travel <= 0 ? 0.0
                : (mouseX - l.sliderTrackX - l.sliderKnobW / 2.0) / travel;
        t = Mth.clamp(t, 0.0, 1.0);
        int value = MIN_COLUMNS + (int) Math.round(t * (MAX_COLUMNS - MIN_COLUMNS));
        value = Mth.clamp(value, MIN_COLUMNS, maxAvailable);
        if (value != settings.getGridColumns()) {
            settings.setGridColumns(value);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        deferredGui = null;
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void renderBackground(GuiGraphics gui) {
        Draw.backdrop(gui, 0, 0, width, height);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Layout l = computeLayout();
        renderBackground(gui);
        Font font = this.font;
        Draw.Palette p = Draw.palette();
        Draw.panel(gui, l.panelX, l.panelY, l.panelW, l.panelH);

        String title = Component.translatable("atlasitems.settings.title").getString();
        int maxTitleW = Math.max(20, l.panelW - 2 * (4 + 16 + 6));
        title = font.plainSubstrByWidth(title, maxTitleW);
        gui.drawString(font, title, l.panelX + (l.panelW - font.width(title)) / 2,
                l.panelY + 8, p.textPrimary, false);
        Draw.dividerDark(gui, l.colX, l.panelY + 25, l.colW);

        boolean baseHover = dropdown == Dropdown.NONE;

        int labelW = l.leftBtn.x >= l.colX ? l.leftBtn.x - l.colX - 4 : l.colW / 2;
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.side").getString(),
                l.colX, l.sideY + 5, Math.max(20, labelW));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.panel_mode").getString(),
                l.colX, l.panelModeY + 5, Math.max(20, l.panelModeBtn.x - l.colX - 4));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.mods").getString(),
                l.colX, l.modsY + 5, Math.max(20, l.modsBtn.x - l.colX - 4));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.columns").getString(),
                l.colX, l.columnsY + 5, Math.max(20, l.sliderTrackX - l.colX - 4));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.theme").getString(),
                l.colX, l.themeY + 5, Math.max(20, l.themeBtn.x - l.colX - 4));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.additional").getString(),
                l.colX, l.extraY + 5, Math.max(20, l.extraHit.x - l.colX - 4));
        drawLabel(gui, font, p, Component.translatable("atlasitems.settings.hotbar_presets").getString(),
                l.colX, l.presetsY + 5, Math.max(20, l.presetsHit.x - l.colX - 4));

        boolean leftSelected = settings.isPanelLeft();
        boolean leftHover = baseHover && l.leftBtn.contains(mouseX, mouseY);
        Draw.optionButton(gui, l.leftBtn.x, l.leftBtn.y, l.leftBtn.w, l.leftBtn.h,
                leftSelected, leftHover);
        gui.drawCenteredString(font, Component.translatable("atlasitems.settings.side.left").getString(),
                l.leftBtn.x + l.leftBtn.w / 2, l.leftBtn.y + (l.leftBtn.h - 8) / 2, p.buttonText);
        boolean rightHover = baseHover && l.rightBtn.contains(mouseX, mouseY);
        Draw.optionButton(gui, l.rightBtn.x, l.rightBtn.y, l.rightBtn.w, l.rightBtn.h,
                !leftSelected, rightHover);
        gui.drawCenteredString(font, Component.translatable("atlasitems.settings.side.right").getString(),
                l.rightBtn.x + l.rightBtn.w / 2, l.rightBtn.y + (l.rightBtn.h - 8) / 2, p.buttonText);

        ModSettings.PanelMode panelMode = settings.getPanelMode();
        boolean panelModeHover = baseHover && l.panelModeBtn.contains(mouseX, mouseY);
        Draw.button(gui, l.panelModeBtn.x, l.panelModeBtn.y, l.panelModeBtn.w, l.panelModeBtn.h,
                panelModeHover || dropdown == Dropdown.PANEL_MODE, true);
        String panelModeText = Component.translatable(panelModeKey(panelMode)).getString();
        drawFittedString(gui, font, panelModeText, l.panelModeBtn.x + 6,
                l.panelModeBtn.y + (l.panelModeBtn.h - 8) / 2, Math.max(10, l.panelModeBtn.w - 22),
                p.buttonText, true);
        Draw.arrowDown(gui, l.panelModeBtn.x + l.panelModeBtn.w - 9,
                l.panelModeBtn.y + l.panelModeBtn.h / 2);

        int maxAvailable = maxAvailableColumns();
        int columns = Math.min(Mth.clamp(settings.getGridColumns(), MIN_COLUMNS, MAX_COLUMNS), maxAvailable);
        double t = (columns - MIN_COLUMNS) / (double) (MAX_COLUMNS - MIN_COLUMNS);
        int knobX = l.sliderTrackX + (int) Math.round(t * (l.sliderTrackW - l.sliderKnobW));
        int knobY = l.columnsY + (CTRL_H - l.sliderKnobH) / 2;
        boolean sliderHover = baseHover && l.sliderHit.contains(mouseX, mouseY);
        Draw.track(gui, l.sliderTrackX, l.sliderTrackY, l.sliderTrackW, 8);
        if (maxAvailable < MAX_COLUMNS) {
            double maxT = (maxAvailable - MIN_COLUMNS) / (double) (MAX_COLUMNS - MIN_COLUMNS);
            int blockedX = l.sliderTrackX
                    + (int) Math.round(maxT * (l.sliderTrackW - l.sliderKnobW)) + l.sliderKnobW;
            int trackRight = l.sliderTrackX + l.sliderTrackW;
            if (blockedX < trackRight) {
                Draw.sliderBlocked(gui, blockedX, l.sliderTrackY, trackRight - blockedX, 8);
            }
        }
        Draw.button(gui, knobX, knobY, l.sliderKnobW, l.sliderKnobH,
                sliderHover || sliderDragging, true);
        String valueText = Integer.toString(columns);
        gui.drawString(font, valueText,
                l.sliderValueX + (l.sliderValueW - font.width(valueText)) / 2,
                l.columnsY + (CTRL_H - 8) / 2, p.textPrimary, false);

        int shownCount = 0;
        for (ItemCatalog.Tab tab : displayTabs) {
            if (!settings.isTabHidden(tab.key)) {
                shownCount++;
            }
        }
        int totalMods = displayTabs.size();
        boolean modsHover = baseHover && l.modsBtn.contains(mouseX, mouseY);
        Draw.button(gui, l.modsBtn.x, l.modsBtn.y, l.modsBtn.w, l.modsBtn.h,
                modsHover || dropdown == Dropdown.MODS, true);
        String modsText = Component.translatable("atlasitems.settings.mods.button",
                shownCount, totalMods).getString();
        modsText = font.plainSubstrByWidth(modsText, Math.max(10, l.modsBtn.w - 22));
        gui.drawString(font, modsText, l.modsBtn.x + 6, l.modsBtn.y + (l.modsBtn.h - 8) / 2,
                p.buttonText, true);
        Draw.arrowDown(gui, l.modsBtn.x + l.modsBtn.w - 9, l.modsBtn.y + l.modsBtn.h / 2);

        boolean themeHover = baseHover && l.themeBtn.contains(mouseX, mouseY);
        Draw.button(gui, l.themeBtn.x, l.themeBtn.y, l.themeBtn.w, l.themeBtn.h,
                themeHover || dropdown == Dropdown.THEME, true);
        String themeText = font.plainSubstrByWidth(
                Component.translatable(themeKey(settings.getTheme())).getString(),
                Math.max(10, l.themeBtn.w - 22));
        gui.drawString(font, themeText, l.themeBtn.x + 6, l.themeBtn.y + (l.themeBtn.h - 8) / 2,
                p.buttonText, true);
        Draw.arrowDown(gui, l.themeBtn.x + l.themeBtn.w - 9, l.themeBtn.y + l.themeBtn.h / 2);

        boolean extraOn = settings.isExtraFeaturesEnabled();
        boolean extraHover = baseHover && l.extraHit.contains(mouseX, mouseY);
        Draw.checkbox(gui, l.extraHit.x, l.extraY + (CTRL_H - 12) / 2, extraOn, extraHover);
        String extraText = Component.translatable("atlasitems.settings.extra_features").getString();
        drawFittedString(gui, font, extraText, l.extraHit.x + 18, l.extraY + (CTRL_H - 8) / 2,
                Math.max(10, l.extraHit.w - 18), extraOn ? p.textPrimary : p.textMuted, false);

        boolean presetsOn = settings.isHotbarPresetsEnabled();
        boolean presetsHover = baseHover && l.presetsHit.contains(mouseX, mouseY);
        Draw.checkbox(gui, l.presetsHit.x, l.presetsY + (CTRL_H - 12) / 2, presetsOn, presetsHover);
        String presetsText = Component.translatable("atlasitems.settings.hotbar_presets.toggle").getString();
        drawFittedString(gui, font, presetsText, l.presetsHit.x + 18, l.presetsY + (CTRL_H - 8) / 2,
                Math.max(10, l.presetsHit.w - 18), presetsOn ? p.textPrimary : p.textMuted, false);

        boolean closeHover = baseHover && l.closeBtn.contains(mouseX, mouseY);
        Draw.button(gui, l.closeBtn.x, l.closeBtn.y, l.closeBtn.w, l.closeBtn.h, closeHover, true);
        gui.drawCenteredString(font, "x", l.closeBtn.x + l.closeBtn.w / 2,
                l.closeBtn.y + (l.closeBtn.h - 8) / 2, p.buttonText);

        if (dropdown != Dropdown.NONE) {
            deferredGui = gui;
            deferredMouseX = mouseX;
            deferredMouseY = mouseY;
        } else {
            deferredGui = null;
            if (l.closeBtn.contains(mouseX, mouseY)) {
                gui.renderComponentTooltip(font,
                        List.<Component>of(Component.translatable("atlasitems.settings.close")), mouseX, mouseY);
            }
        }
    }

    public boolean renderDropdownOnTop() {
        GuiGraphics gui = deferredGui;
        deferredGui = null;
        if (gui == null || dropdown == Dropdown.NONE || minecraft == null || minecraft.screen != this) {
            return false;
        }
        Layout l = computeLayout();
        Draw.Palette p = Draw.palette();
        gui.pose().pushPose();
        gui.pose().translate(0.0F, 0.0F, 500.0F);
        try {
            if (dropdown == Dropdown.MODS) {
                drawModsMenu(gui, font, p, l, deferredMouseX, deferredMouseY);
            } else if (dropdown == Dropdown.PANEL_MODE) {
                drawPanelModeMenu(gui, font, p, l, deferredMouseX, deferredMouseY);
            } else if (dropdown == Dropdown.THEME) {
                drawThemeMenu(gui, font, p, l, deferredMouseX, deferredMouseY);
            }
        } finally {
            gui.pose().popPose();
        }
        gui.flush();
        return true;
    }

    private static void drawLabel(GuiGraphics gui, Font font, Draw.Palette p, String text,
            int x, int y, int maxW) {
        String fitted = font.plainSubstrByWidth(text, Math.max(4, maxW));
        gui.drawString(font, fitted, x, y, p.textPrimary, false);
    }

    private static void drawFittedString(GuiGraphics gui, Font font, String text, int x, int y,
            int maxW, int color, boolean shadow) {
        int width = font.width(text);
        if (width <= maxW) {
            gui.drawString(font, text, x, y, color, shadow);
            return;
        }
        float scale = Math.max(0.5F, maxW / (float) width);
        float offsetY = y + (8.0F - 8.0F * scale) / 2.0F;
        gui.pose().pushPose();
        gui.pose().translate(x, offsetY, 0.0F);
        gui.pose().scale(scale, scale, 1.0F);
        gui.drawString(font, text, 0, 0, color, shadow);
        gui.pose().popPose();
    }

    private void drawPanelModeMenu(GuiGraphics gui, Font font, Draw.Palette p, Layout l,
            int mouseX, int mouseY) {
        Rect m = l.panelModeMenu;
        Draw.menu(gui, m.x, m.y, m.w, m.h);
        ModSettings.PanelMode current = settings.getPanelMode();
        ModSettings.PanelMode[] modes = ModSettings.PanelMode.values();
        boolean mouseInMenu = m.contains(mouseX, mouseY);
        int rowRight = m.right() - 4;
        for (int i = 0; i < modes.length; i++) {
            int rowY = m.y + MENU_PAD + i * MODS_ROW_H;
            boolean hov = mouseInMenu && mouseX >= m.x + 1 && mouseX < rowRight
                    && mouseY >= rowY && mouseY < rowY + MODS_ROW_H;
            boolean selected = modes[i] == current;
            if (hov) {
                Draw.rowHover(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
            } else if (selected) {
                Draw.rowSelected(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
            }
            Draw.checkbox(gui, m.x + 5, rowY + 2, selected, hov);
            String label = Component.translatable(panelModeKey(modes[i])).getString();
            int maxLabelW = Math.max(8, rowRight - (m.x + 23) - 4);
            drawFittedString(gui, font, label, m.x + 23, rowY + 4, maxLabelW, p.textPrimary, false);
        }
    }

    private void drawThemeMenu(GuiGraphics gui, Font font, Draw.Palette p, Layout l,
            int mouseX, int mouseY) {
        Rect m = l.themeMenu;
        Draw.menu(gui, m.x, m.y, m.w, m.h);
        ModSettings.Theme current = settings.getTheme();
        ModSettings.Theme[] themes = ModSettings.Theme.values();
        boolean mouseInMenu = m.contains(mouseX, mouseY);
        int rowRight = m.right() - 4;
        for (int i = 0; i < themes.length; i++) {
            int rowY = m.y + MENU_PAD + i * MODS_ROW_H;
            boolean hov = mouseInMenu && mouseX >= m.x + 1 && mouseX < rowRight
                    && mouseY >= rowY && mouseY < rowY + MODS_ROW_H;
            boolean selected = themes[i] == current;
            if (hov) {
                Draw.rowHover(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
            } else if (selected) {
                Draw.rowSelected(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
            }
            Draw.checkbox(gui, m.x + 5, rowY + 2, selected, hov);
            String label = Component.translatable(themeKey(themes[i])).getString();
            int maxLabelW = Math.max(8, rowRight - (m.x + 23) - 4);
            drawFittedString(gui, font, label, m.x + 23, rowY + 4, maxLabelW, p.textPrimary, false);
        }
    }

    private void drawModsMenu(GuiGraphics gui, Font font, Draw.Palette p, Layout l,
            int mouseX, int mouseY) {
        Rect m = l.modsMenu;
        Draw.menu(gui, m.x, m.y, m.w, m.h);
        int rowRight = modsRowRight(l);
        boolean mouseInMenu = m.contains(mouseX, mouseY);
        int headerBottom = l.modsListTop + MODS_HEADER_ROWS * MODS_ROW_H;
        for (int i = 0; i < MODS_HEADER_ROWS && i < displayTabs.size(); i++) {
            ItemCatalog.Tab tab = displayTabs.get(i);
            int rowY = l.modsListTop + i * MODS_ROW_H;
            boolean hov = mouseInMenu && mouseY >= rowY && mouseY < rowY + MODS_ROW_H
                    && mouseX >= m.x + 1 && mouseX < rowRight;
            if (hov) {
                Draw.rowHover(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
            }
            boolean shown = !settings.isTabHidden(tab.key);
            Draw.checkbox(gui, m.x + 5, rowY + 2, shown, hov);
            String label = font.plainSubstrByWidth(modTabLabel(tab).getString(),
                    Math.max(8, rowRight - (m.x + 23) - 4));
            gui.drawString(font, label, m.x + 23, rowY + 4,
                    shown ? p.textPrimary : p.textMuted, false);
        }
        if (l.modsScrollRows > 0) {
            int sepY = l.modsSepY + 2;
            Draw.divider(gui, m.x + 5, sepY, m.right() - 5 - (m.x + 5));
            if (l.modsVisibleRows > 0 && l.modsListBottom > l.modsModsTop) {
                gui.enableScissor(m.x + 1, l.modsModsTop, rowRight, l.modsListBottom);
                for (int i = 0; i < l.modsVisibleRows; i++) {
                    int idx = modScroll + i;
                    if (idx >= l.modsScrollRows) {
                        break;
                    }
                    ItemCatalog.Tab tab = displayTabs.get(MODS_HEADER_ROWS + idx);
                    int rowY = l.modsModsTop + i * MODS_ROW_H;
                    boolean hov = mouseInMenu && mouseY >= rowY && mouseY < rowY + MODS_ROW_H
                            && mouseX >= m.x + 1 && mouseX < rowRight;
                    if (hov) {
                        Draw.rowHover(gui, m.x + 2, rowY, rowRight - (m.x + 2), MODS_ROW_H);
                    }
                    boolean shown = !settings.isTabHidden(tab.key);
                    Draw.checkbox(gui, m.x + 5, rowY + 2, shown, hov);
                    String label = font.plainSubstrByWidth(modTabLabel(tab).getString(),
                            Math.max(8, rowRight - (m.x + 23) - 4));
                    gui.drawString(font, label, m.x + 23, rowY + 4,
                            shown ? p.textPrimary : p.textMuted, false);
                }
                gui.disableScissor();
            }
        }

        if (l.modsMaxScroll > 0) {
            int sx = modsTrackX(l);
            int sy = l.modsModsTop;
            int sh = modsTrackH(l);
            Draw.track(gui, sx, sy, TRACK_W, sh);
            int thumbH = modsThumbH(l);
            int thumbY = modsThumbY(l, thumbH);
            Draw.thumb(gui, sx + 1, thumbY, TRACK_W - 2, thumbH, modsScrollbarDragging);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Layout l = computeLayout();
        if (button != 0) {
            return true;
        }
        if (dropdown == Dropdown.MODS) {
            if (l.modsMenu.contains(mx, my)) {
                if (inModsScrollbar(l, mx, my)) {
                    int thumbH = modsThumbH(l);
                    int thumbY = modsThumbY(l, thumbH);
                    if (my >= thumbY && my < thumbY + thumbH) {
                        modsScrollGrab = my - thumbY;
                    } else {
                        modsScrollGrab = thumbH / 2.0;
                        updateModsScrollFromMouse(l, my);
                    }
                    modsScrollbarDragging = true;
                    return true;
                }
                boolean inRowX = mx >= l.modsMenu.x + 1 && mx < modsRowRight(l);
                int headerBottom = l.modsListTop + MODS_HEADER_ROWS * MODS_ROW_H;
                if (inRowX && my >= l.modsListTop && my < headerBottom) {
                    int row = (int) ((my - l.modsListTop) / MODS_ROW_H);
                    if (row >= 0 && row < MODS_HEADER_ROWS && row < displayTabs.size()) {
                        ItemCatalog.Tab tab = displayTabs.get(row);
                        settings.setTabHidden(tab.key, !settings.isTabHidden(tab.key));
                        Draw.click(minecraft);
                    }
                } else if (inRowX && l.modsScrollRows > 0 && my >= l.modsModsTop
                        && my < l.modsListBottom) {
                    int row = (int) ((my - l.modsModsTop) / MODS_ROW_H);
                    if (row >= 0 && row < l.modsVisibleRows) {
                        int idx = modScroll + row;
                        if (idx >= 0 && idx < l.modsScrollRows) {
                            ItemCatalog.Tab tab = displayTabs.get(MODS_HEADER_ROWS + idx);
                            settings.setTabHidden(tab.key, !settings.isTabHidden(tab.key));
                            Draw.click(minecraft);
                        }
                    }
                }
                return true;
            }
            if (l.modsBtn.contains(mx, my)) {
                dropdown = Dropdown.NONE;
                Draw.click(minecraft);
                return true;
            }
            if (l.panelModeBtn.contains(mx, my)) {
                dropdown = Dropdown.PANEL_MODE;
                Draw.click(minecraft);
                return true;
            }
            if (l.themeBtn.contains(mx, my)) {
                dropdown = Dropdown.THEME;
                Draw.click(minecraft);
                return true;
            }
            dropdown = Dropdown.NONE;
            return true;
        }
        if (dropdown == Dropdown.PANEL_MODE) {
            if (l.panelModeMenu.contains(mx, my)) {
                ModSettings.PanelMode[] modes = ModSettings.PanelMode.values();
                int rowTop = l.panelModeMenu.y + MENU_PAD;
                int rowBottom = rowTop + modes.length * MODS_ROW_H;
                int rowRight = l.panelModeMenu.right() - 4;
                if (my >= rowTop && my < rowBottom
                        && mx >= l.panelModeMenu.x + 1 && mx < rowRight) {
                    int row = (int) ((my - rowTop) / MODS_ROW_H);
                    if (row >= 0 && row < modes.length) {
                        settings.setPanelMode(modes[row]);
                    }
                }
                dropdown = Dropdown.NONE;
                Draw.click(minecraft);
                return true;
            }
            if (l.panelModeBtn.contains(mx, my)) {
                dropdown = Dropdown.NONE;
                Draw.click(minecraft);
                return true;
            }
            if (l.modsBtn.contains(mx, my)) {
                dropdown = Dropdown.MODS;
                Draw.click(minecraft);
                return true;
            }
            if (l.themeBtn.contains(mx, my)) {
                dropdown = Dropdown.THEME;
                Draw.click(minecraft);
                return true;
            }
            dropdown = Dropdown.NONE;
            return true;
        }
        if (dropdown == Dropdown.THEME) {
            if (l.themeMenu.contains(mx, my)) {
                ModSettings.Theme[] themes = ModSettings.Theme.values();
                int rowTop = l.themeMenu.y + MENU_PAD;
                int rowBottom = rowTop + themes.length * MODS_ROW_H;
                int rowRight = l.themeMenu.right() - 4;
                if (my >= rowTop && my < rowBottom
                        && mx >= l.themeMenu.x + 1 && mx < rowRight) {
                    int row = (int) ((my - rowTop) / MODS_ROW_H);
                    if (row >= 0 && row < themes.length) {
                        settings.setTheme(themes[row]);
                    }
                }
                dropdown = Dropdown.NONE;
                Draw.click(minecraft);
                return true;
            }
            if (l.themeBtn.contains(mx, my)) {
                dropdown = Dropdown.NONE;
                Draw.click(minecraft);
                return true;
            }
            if (l.modsBtn.contains(mx, my)) {
                dropdown = Dropdown.MODS;
                Draw.click(minecraft);
                return true;
            }
            if (l.panelModeBtn.contains(mx, my)) {
                dropdown = Dropdown.PANEL_MODE;
                Draw.click(minecraft);
                return true;
            }
            dropdown = Dropdown.NONE;
            return true;
        }
        if (l.closeBtn.contains(mx, my)) {
            Draw.click(minecraft);
            onClose();
            return true;
        }
        if (l.leftBtn.contains(mx, my)) {
            if (!settings.isPanelLeft()) {
                settings.setPanelLeft(true);
                Draw.click(minecraft);
            }
            return true;
        }
        if (l.rightBtn.contains(mx, my)) {
            if (settings.isPanelLeft()) {
                settings.setPanelLeft(false);
                Draw.click(minecraft);
            }
            return true;
        }
        if (l.panelModeBtn.contains(mx, my)) {
            dropdown = Dropdown.PANEL_MODE;
            Draw.click(minecraft);
            return true;
        }
        if (l.modsBtn.contains(mx, my)) {
            dropdown = Dropdown.MODS;
            Draw.click(minecraft);
            return true;
        }
        if (l.themeBtn.contains(mx, my)) {
            dropdown = Dropdown.THEME;
            Draw.click(minecraft);
            return true;
        }
        if (l.extraHit.contains(mx, my)) {
            settings.setExtraFeaturesEnabled(!settings.isExtraFeaturesEnabled());
            Draw.click(minecraft);
            return true;
        }
        if (l.presetsHit.contains(mx, my)) {
            settings.setHotbarPresetsEnabled(!settings.isHotbarPresetsEnabled());
            Draw.click(minecraft);
            return true;
        }
        if (l.sliderHit.contains(mx, my)) {
            sliderDragging = true;
            updateSliderFromMouse(mx, l);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            sliderDragging = false;
            modsScrollbarDragging = false;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dragX, double dragY) {
        if (button == 0) {
            Layout l = computeLayout();
            if (sliderDragging) {
                updateSliderFromMouse(mx, l);
                return true;
            }
            if (modsScrollbarDragging && dropdown == Dropdown.MODS) {
                updateModsScrollFromMouse(l, my);
                return true;
            }
        }
        return super.mouseDragged(mx, my, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        Layout l = computeLayout();
        if (dropdown == Dropdown.PANEL_MODE || dropdown == Dropdown.THEME) {
            return true;
        }
        if (dropdown == Dropdown.MODS) {
            if (l.modsMenu.contains(mx, my) && l.modsMaxScroll > 0 && delta != 0) {
                int dir = (int) Math.signum(delta);
                modScroll = Mth.clamp(modScroll - dir, 0, l.modsMaxScroll);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            Draw.click(minecraft);
            if (dropdown != Dropdown.NONE) {
                dropdown = Dropdown.NONE;
            } else {
                onClose();
            }
            return true;
        }
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            Draw.click(minecraft);
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
