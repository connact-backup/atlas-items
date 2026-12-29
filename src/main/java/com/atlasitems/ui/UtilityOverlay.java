package com.atlasitems.ui;

import java.util.ArrayList;
import java.util.List;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.HotbarPresets;
import com.atlasitems.ModSettings;
import com.atlasitems.mixin.AbstractContainerScreenAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

public final class UtilityOverlay {
    public static final class PanelBlock {
        public static final PanelBlock NONE = new PanelBlock(false, false, 0, 0, 0);

        public final boolean active;
        public final boolean onLeft;
        public final int left;
        public final int right;
        public final int rightSideMinX;

        public PanelBlock(boolean active, boolean onLeft, int left, int right, int rightSideMinX) {
            this.active = active;
            this.onLeft = onLeft;
            this.left = left;
            this.right = right;
            this.rightSideMinX = rightSideMinX;
        }
    }

    private static final int BTN_CLEAR = 0;
    private static final int BTN_WEATHER = 1;
    private static final int BTN_GAMEMODE = 2;
    private static final int BTN_HEAL = 3;
    private static final int BTN_MORNING = 4;
    private static final int BTN_EVENING = 5;
    private static final int BTN_NIGHT = 6;
    private static final int BTN_MIDNIGHT = 7;

    private static final int MENU_NONE = 0;
    private static final int MENU_WEATHER = 1;
    private static final int MENU_GAMEMODE = 2;

    private static final int MARGIN = 3;
    private static final int EFFECTS_RESERVE = 36;
    private static final int PREFERRED_BTN = 16;
    private static final int MIN_BTN = 14;
    private static final int MENU_PAD = 2;
    private static final int MENU_ROW_H = 13;
    private static final float MENU_TEXT_SCALE = 0.75F;
    private static final int PRESET_COL_MAX_W = 64;
    private static final int PRESET_ROW_H = 18;
    private static final int PRESET_ROW_GAP = 2;
    private static final int PRESET_COL_GAP = 2;
    private static final int PRESET_DELETE_SIZE = 14;
    private static final int PRESET_MIN_ROW_H = 12;
    private static final int PRESET_COLUMN_GAP = 4;
    private static final long SELECTION_OVERRIDE_MS = 5000L;

    private static final String[] WEATHER_IDS = { "clear", "rain", "thunder" };
    private static final GameType[] GAMEMODES = {
            GameType.CREATIVE,
            GameType.SURVIVAL,
            GameType.ADVENTURE,
            GameType.SPECTATOR
    };

    private static final String[] SQUARE_KEYS = {
            "atlasitems.extra.clear",
            "atlasitems.extra.weather",
            "atlasitems.extra.gamemode",
            "atlasitems.extra.heal",
            "atlasitems.extra.time.morning",
            "atlasitems.extra.time.evening",
            "atlasitems.extra.time.night",
            "atlasitems.extra.time.midnight"
    };

    private final Minecraft mc;
    private final AbstractContainerScreen<?> screen;
    private int openMenu = MENU_NONE;
    private int weatherOverride = -1;
    private long weatherOverrideAt;
    private int gamemodeOverride = -1;
    private long gamemodeOverrideAt;

    private static final class Layout {
        boolean visible;
        boolean commandsEnabled;
        boolean creative;
        boolean onRight;
        int btn;
        int gap;
        int clusterX;
        int clusterY;
        int clusterW;
        int clusterH;
        int zoneStart;
        int zoneEnd;
        int zoneW;
        int menuX;
        int menuW;
        int menuY;
        Rect weatherMenu;
        Rect gamemodeMenu;
        final Rect[] squares = new Rect[8];
        final Rect[] presetToggles = new Rect[HotbarPresets.COUNT];
        final Rect[] presetDeletes = new Rect[HotbarPresets.COUNT];
    }

    public UtilityOverlay(Minecraft mc, AbstractContainerScreen<?> screen) {
        this.mc = mc;
        this.screen = screen;
    }

    public boolean isMenuOpen() {
        return openMenu != MENU_NONE;
    }

    public boolean closeMenu() {
        if (openMenu != MENU_NONE) {
            openMenu = MENU_NONE;
            return true;
        }
        return false;
    }

    private Layout computeLayout(PanelBlock block) {
        Layout l = new Layout();
        ModSettings settings = ModSettings.get();
        if (mc == null || mc.player == null || screen == null
                || !AtlasItemsClient.isNetworkGame(mc)) {
            return l;
        }
        boolean showActions = settings.isExtraFeaturesEnabled();
        boolean showPresets = settings.isHotbarPresetsEnabled() && !RecipeBookTabs.isRecipeBookOpen(screen);
        if (!showActions && !showPresets) {
            openMenu = MENU_NONE;
            return l;
        }
        int sw = screen.width;
        int sh = screen.height;
        if (sw <= 0 || sh <= 0) {
            return l;
        }
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) screen;
        int left = acc.getLeftPos();
        boolean onRight = settings.isPanelLeft();
        l.onRight = onRight;
        l.commandsEnabled = AtlasItemsClient.hasCommandPermission(mc);
        l.creative = mc.player.isCreative();

        int sizeW = left - EFFECTS_RESERVE - MARGIN;
        if (sizeW <= 0) {
            return l;
        }
        l.zoneW = sizeW;

        int gap = 2;
        int btn = PREFERRED_BTN;
        if (sizeW < 4 * btn + 3 * gap) {
            btn = (sizeW - 3 * gap) / 4;
            if (btn < 16) {
                gap = 1;
                btn = (sizeW - 3 * gap) / 4;
            }
        }
        boolean clusterFits = btn >= MIN_BTN;
        if (clusterFits) {
            btn = Math.min(btn, PREFERRED_BTN);
            l.btn = btn;
            l.gap = gap;
            l.clusterW = 4 * btn + 3 * gap;
            l.clusterH = 2 * btn + gap;
            l.clusterX = onRight ? sw - MARGIN - l.clusterW : MARGIN;
            l.clusterY = MARGIN;
            l.zoneStart = l.clusterX;
            l.zoneEnd = l.clusterX + l.clusterW;
        }

        boolean actionsBuilt = false;
        if (showActions && clusterFits) {
            for (int i = 0; i < SQUARE_KEYS.length; i++) {
                int row = i / 4;
                int col = i % 4;
                l.squares[i] = new Rect(
                        l.clusterX + col * (btn + gap),
                        l.clusterY + row * (btn + gap),
                        btn, btn);
            }

            l.menuW = l.clusterW;
            l.menuX = l.clusterX;
            l.menuY = l.clusterY + l.clusterH + 3;
            l.weatherMenu = new Rect(l.menuX, l.menuY, l.menuW,
                    MENU_PAD * 2 + WEATHER_IDS.length * MENU_ROW_H);
            l.gamemodeMenu = new Rect(l.menuX, l.menuY, l.menuW,
                    MENU_PAD * 2 + GAMEMODES.length * MENU_ROW_H);
            actionsBuilt = true;
        }
        if (!actionsBuilt) {
            openMenu = MENU_NONE;
        }

        boolean presetsBuilt = false;
        if (showPresets) {
            int colW = Math.min(sizeW, PRESET_COL_MAX_W);
            int colStartY = clusterFits ? MARGIN + l.clusterH + PRESET_COLUMN_GAP : MARGIN;
            int availH = sh - MARGIN - colStartY;
            int rowGap = PRESET_ROW_GAP;
            int rowH = PRESET_ROW_H;
            if (HotbarPresets.COUNT * rowH + (HotbarPresets.COUNT - 1) * rowGap > availH) {
                rowGap = 1;
                rowH = (availH - (HotbarPresets.COUNT - 1) * rowGap) / HotbarPresets.COUNT;
            }
            if (rowH >= PRESET_MIN_ROW_H) {
                rowH = Math.min(rowH, PRESET_ROW_H);
                int deleteSize = Math.min(PRESET_DELETE_SIZE, rowH);
                int toggleW = colW - PRESET_COL_GAP - deleteSize;
                if (toggleW >= 14) {
                    int colX = onRight ? sw - MARGIN - colW : MARGIN;
                    for (int i = 0; i < HotbarPresets.COUNT; i++) {
                        int y = colStartY + i * (rowH + rowGap);
                        l.presetToggles[i] = new Rect(colX, y, toggleW, rowH);
                        l.presetDeletes[i] = new Rect(colX + toggleW + PRESET_COL_GAP,
                                y + (rowH - deleteSize) / 2, deleteSize, deleteSize);
                    }
                    presetsBuilt = true;
                }
            }
        }
        if (!actionsBuilt && !presetsBuilt) {
            return l;
        }
        l.visible = true;
        return l;
    }

    private static int squareIndexAt(Layout l, double mx, double my) {
        for (int i = 0; i < l.squares.length; i++) {
            Rect r = l.squares[i];
            if (r != null && r.contains(mx, my)) {
                return i;
            }
        }
        return -1;
    }

    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick, PanelBlock block) {
        Layout l = computeLayout(block);
        if (!l.visible) {
            openMenu = MENU_NONE;
            return;
        }
        Draw.Palette p = Draw.palette();
        Font font = mc.font;
        for (int i = 0; i < l.squares.length; i++) {
            Rect r = l.squares[i];
            if (r == null) {
                continue;
            }
            boolean enabled = l.commandsEnabled;
            boolean hover = enabled && r.contains(mouseX, mouseY);
            boolean active = (i == BTN_WEATHER && openMenu == MENU_WEATHER)
                    || (i == BTN_GAMEMODE && openMenu == MENU_GAMEMODE);
            Draw.button(gui, r.x, r.y, r.w, r.h, hover || active, enabled);
            int iconSize = Math.max(8, r.w - 4);
            int ix = r.x + (r.w - iconSize) / 2;
            int iy = r.y + (r.h - iconSize) / 2;
            Draw.extraIcon(gui, i, ix, iy, iconSize, enabled);
        }
        drawPresets(gui, font, p, l, mouseX, mouseY);
    }

    public void renderMenu(GuiGraphics gui, int mouseX, int mouseY, PanelBlock block) {
        Layout l = computeLayout(block);
        if (!l.visible || openMenu == MENU_NONE) {
            return;
        }
        gui.pose().pushPose();
        gui.pose().translate(0.0F, 0.0F, 300.0F);
        try {
            drawMenu(gui, mc.font, Draw.palette(), l, mouseX, mouseY);
        } finally {
            gui.pose().popPose();
        }
        gui.flush();
    }

    private void drawMenu(GuiGraphics gui, Font font, Draw.Palette p, Layout l, int mouseX, int mouseY) {
        boolean weather = openMenu == MENU_WEATHER;
        Rect m = weather ? l.weatherMenu : l.gamemodeMenu;
        if (m == null) {
            return;
        }
        Draw.menu(gui, m.x, m.y, m.w, m.h);
        int count = menuRowCount();
        int selected = weather ? selectedWeatherIndex() : selectedGamemodeIndex();
        boolean mouseInMenu = m.contains(mouseX, mouseY);
        int rowRight = m.right() - 3;
        for (int i = 0; i < count; i++) {
            int rowY = m.y + MENU_PAD + i * MENU_ROW_H;
            boolean hov = mouseInMenu && mouseX >= m.x + 1 && mouseX < rowRight
                    && mouseY >= rowY && mouseY < rowY + MENU_ROW_H;
            if (i == selected) {
                Draw.rowSelected(gui, m.x + 2, rowY, rowRight - (m.x + 2), MENU_ROW_H);
            } else if (hov) {
                Draw.rowHover(gui, m.x + 2, rowY, rowRight - (m.x + 2), MENU_ROW_H);
            }
            Draw.checkbox(gui, m.x + 4, rowY + (MENU_ROW_H - 12) / 2, i == selected, hov);
            String label = Component.translatable(menuLabelKey(weather, i)).getString();
            drawMenuLabel(gui, font, label, m.x + 18, rowY,
                    Math.max(8, rowRight - (m.x + 18)), p.textPrimary);
        }
    }

    private void drawPresets(GuiGraphics gui, Font font, Draw.Palette p, Layout l, int mouseX, int mouseY) {
        HotbarPresets presets = HotbarPresets.get();
        for (int i = 0; i < HotbarPresets.COUNT; i++) {
            Rect toggle = l.presetToggles[i];
            if (toggle == null) {
                continue;
            }
            Rect delete = l.presetDeletes[i];
            boolean has = presets.has(i);
            boolean toggleEnabled = l.creative;
            boolean menuOpen = openMenu != MENU_NONE;
            boolean hoverToggle = toggleEnabled && !menuOpen && toggle.contains(mouseX, mouseY);
            Draw.button(gui, toggle.x, toggle.y, toggle.w, toggle.h, hoverToggle, toggleEnabled);
            String num = Integer.toString(i + 1);
            String full = Component.translatable(
                    has ? "atlasitems.extra.preset.load" : "atlasitems.extra.preset.save", num).getString();
            String compact = Component.translatable(
                    has ? "atlasitems.extra.preset.load.short" : "atlasitems.extra.preset.save.short", num).getString();
            drawPresetLabel(gui, font, toggle, full, compact,
                    toggleEnabled ? p.buttonText : p.buttonTextDisabled);

            boolean deleteEnabled = has;
            boolean hoverDelete = deleteEnabled && !menuOpen && delete.contains(mouseX, mouseY);
            Draw.button(gui, delete.x, delete.y, delete.w, delete.h, hoverDelete, deleteEnabled);
            Draw.cross(gui, delete.x + (delete.w - 6) / 2, delete.y + (delete.h - 6) / 2);
        }
    }

    private int menuRowCount() {
        if (openMenu == MENU_WEATHER) {
            return WEATHER_IDS.length;
        }
        if (openMenu == MENU_GAMEMODE) {
            return GAMEMODES.length;
        }
        return 0;
    }

    private int selectedWeatherIndex() {
        int actual = currentWeatherIndex();
        if (weatherOverride >= 0) {
            if (actual == weatherOverride
                    || Util.getMillis() - weatherOverrideAt > SELECTION_OVERRIDE_MS) {
                weatherOverride = -1;
            } else {
                return weatherOverride;
            }
        }
        return actual;
    }

    private int currentWeatherIndex() {
        if (mc.level == null) {
            return 0;
        }
        if (mc.level.isThundering()) {
            return 2;
        }
        if (mc.level.isRaining()) {
            return 1;
        }
        return 0;
    }

    private int selectedGamemodeIndex() {
        int actual = currentGamemodeIndex();
        if (gamemodeOverride >= 0) {
            if (actual == gamemodeOverride
                    || Util.getMillis() - gamemodeOverrideAt > SELECTION_OVERRIDE_MS) {
                gamemodeOverride = -1;
            } else {
                return gamemodeOverride;
            }
        }
        return actual;
    }

    private int currentGamemodeIndex() {
        GameType current = AtlasItemsClient.currentGameType(mc);
        for (int i = 0; i < GAMEMODES.length; i++) {
            if (GAMEMODES[i] == current) {
                return i;
            }
        }
        return -1;
    }

    private static String menuLabelKey(boolean weather, int index) {
        if (weather) {
            return "atlasitems.extra.weather." + WEATHER_IDS[index];
        }
        return "atlasitems.extra.gamemode." + GAMEMODES[index].getSerializedName();
    }

    public boolean clicked(double mx, double my, int button, PanelBlock block) {
        Layout l = computeLayout(block);
        if (!l.visible) {
            openMenu = MENU_NONE;
            return false;
        }
        int sq = squareIndexAt(l, mx, my);
        if (sq >= 0) {
            if (button == 0) {
                if (sq == BTN_WEATHER || sq == BTN_GAMEMODE) {
                    if (l.commandsEnabled) {
                        int target = sq == BTN_WEATHER ? MENU_WEATHER : MENU_GAMEMODE;
                        openMenu = openMenu == target ? MENU_NONE : target;
                        Draw.click(mc);
                    }
                } else {
                    openMenu = MENU_NONE;
                    if (l.commandsEnabled) {
                        executeSquareAction(sq);
                        Draw.click(mc);
                    }
                }
            }
            return true;
        }
        if (openMenu != MENU_NONE) {
            if (button == 0) {
                Rect m = openMenu == MENU_WEATHER ? l.weatherMenu : l.gamemodeMenu;
                if (m != null && m.contains(mx, my)) {
                    int count = menuRowCount();
                    int rowTop = m.y + MENU_PAD;
                    int rowBottom = rowTop + count * MENU_ROW_H;
                    int rowRight = m.right() - 4;
                    if (my >= rowTop && my < rowBottom && mx >= m.x + 1 && mx < rowRight) {
                        int row = (int) ((my - rowTop) / MENU_ROW_H);
                        if (row >= 0 && row < count) {
                            selectMenuRow(row);
                            Draw.click(mc);
                        }
                    }
                    return true;
                }
            }
            openMenu = MENU_NONE;
            return true;
        }
        HotbarPresets presets = HotbarPresets.get();
        for (int i = 0; i < HotbarPresets.COUNT; i++) {
            Rect toggle = l.presetToggles[i];
            if (toggle != null && toggle.contains(mx, my)) {
                if (button == 0 && l.creative) {
                    if (presets.has(i)) {
                        loadPreset(i);
                    } else {
                        savePreset(i);
                    }
                    Draw.click(mc);
                }
                return true;
            }
            Rect delete = l.presetDeletes[i];
            if (delete != null && delete.contains(mx, my)) {
                if (button == 0 && presets.has(i)) {
                    presets.delete(i);
                    Draw.click(mc);
                }
                return true;
            }
        }
        return false;
    }

    private void executeSquareAction(int idx) {
        switch (idx) {
            case BTN_CLEAR -> sendCommand("clear @s");
            case BTN_HEAL -> sendCommand("effect give @s minecraft:instant_health 1 10 true");
            case BTN_MORNING -> sendCommand("time set day");
            case BTN_EVENING -> sendCommand("time set 12000");
            case BTN_NIGHT -> sendCommand("time set night");
            case BTN_MIDNIGHT -> sendCommand("time set midnight");
            default -> {
            }
        }
    }

    private void selectMenuRow(int row) {
        if (openMenu == MENU_WEATHER) {
            if (row >= 0 && row < WEATHER_IDS.length) {
                weatherOverride = row;
                weatherOverrideAt = Util.getMillis();
                sendCommand("weather " + WEATHER_IDS[row]);
            }
        } else if (openMenu == MENU_GAMEMODE) {
            if (row >= 0 && row < GAMEMODES.length) {
                gamemodeOverride = row;
                gamemodeOverrideAt = Util.getMillis();
                sendCommand("gamemode " + GAMEMODES[row].getSerializedName() + " @s");
            }
        }
    }

    private void sendCommand(String command) {
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        mc.getConnection().sendCommand(command);
    }

    private void savePreset(int index) {
        if (mc.player == null) {
            return;
        }
        HotbarPresets.get().save(index, mc.player.getInventory().items);
    }

    private void loadPreset(int index) {
        if (mc.player == null || mc.gameMode == null || !mc.player.isCreative()) {
            return;
        }
        List<ItemStack> preset = HotbarPresets.get().copyOf(index);
        if (preset == null) {
            return;
        }
        LocalPlayer player = mc.player;
        for (int i = 0; i < HotbarPresets.SLOTS; i++) {
            ItemStack stack = i < preset.size() ? preset.get(i).copy() : ItemStack.EMPTY;
            player.getInventory().setItem(i, stack.copy());
            mc.gameMode.handleCreativeModeItemAdd(stack, InventoryMenu.USE_ROW_SLOT_START + i);
        }
    }

    public List<Component> tooltipLines(int mouseX, int mouseY, PanelBlock block) {
        Layout l = computeLayout(block);
        if (!l.visible) {
            return null;
        }
        if (openMenu != MENU_NONE) {
            Rect m = openMenu == MENU_WEATHER ? l.weatherMenu : l.gamemodeMenu;
            if (m.contains(mouseX, mouseY)) {
                return null;
            }
        }
        int sq = squareIndexAt(l, mouseX, mouseY);
        if (sq >= 0) {
            List<Component> lines = new ArrayList<>(2);
            lines.add(Component.translatable(SQUARE_KEYS[sq]));
            if (!l.commandsEnabled) {
                lines.add(Component.translatable("atlasitems.extra.need_permission")
                        .withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
        if (openMenu != MENU_NONE) {
            return null;
        }
        HotbarPresets presets = HotbarPresets.get();
        for (int i = 0; i < HotbarPresets.COUNT; i++) {
            Rect toggle = l.presetToggles[i];
            if (toggle != null && toggle.contains(mouseX, mouseY)) {
                boolean has = presets.has(i);
                List<Component> lines = new ArrayList<>(2);
                lines.add(Component.translatable(has
                        ? "atlasitems.extra.preset.load_tooltip"
                        : "atlasitems.extra.preset.save_tooltip"));
                if (!l.creative) {
                    lines.add(Component.translatable("atlasitems.extra.creative_required")
                            .withStyle(ChatFormatting.GRAY));
                }
                return lines;
            }
            Rect delete = l.presetDeletes[i];
            if (delete != null && delete.contains(mouseX, mouseY)) {
                List<Component> lines = new ArrayList<>(2);
                lines.add(Component.translatable("atlasitems.extra.preset.delete"));
                if (presets.has(i)) {
                    lines.add(Component.translatable("atlasitems.extra.preset.delete_hint",
                            Integer.toString(i + 1)).withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(Component.translatable("atlasitems.extra.preset.empty_hint")
                            .withStyle(ChatFormatting.GRAY));
                }
                return lines;
            }
        }
        return null;
    }

    private static void drawPresetLabel(GuiGraphics gui, Font font, Rect r,
            String full, String compact, int color) {
        int maxW = Math.max(6, r.w - 4);
        String text = full;
        int textW = font.width(full);
        float scale = 1.0F;
        if (textW > maxW) {
            text = compact;
            textW = font.width(compact);
            if (textW > maxW) {
                scale = maxW / (float) textW;
            }
        }
        if (scale >= 1.0F) {
            int x = r.x + (r.w - textW) / 2;
            int y = r.y + (r.h - 8) / 2;
            gui.drawString(font, text, x, y, color, true);
            return;
        }
        float scaledW = textW * scale;
        float x = r.x + (r.w - scaledW) / 2.0F;
        float y = r.y + (r.h - 8.0F * scale) / 2.0F;
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0.0F);
        gui.pose().scale(scale, scale, 1.0F);
        gui.drawString(font, text, 0, 0, color, true);
        gui.pose().popPose();
    }

    private static void drawMenuLabel(GuiGraphics gui, Font font, String text, int x, int rowY,
            int maxW, int color) {
        int width = font.width(text);
        float scale = Math.min(MENU_TEXT_SCALE, maxW / (float) Math.max(1, width));
        float offsetY = rowY + (MENU_ROW_H - 8.0F * scale) / 2.0F;
        gui.pose().pushPose();
        gui.pose().translate((float) x, offsetY, 0.0F);
        gui.pose().scale(scale, scale, 1.0F);
        gui.drawString(font, text, 0, 0, color, false);
        gui.pose().popPose();
    }
}
