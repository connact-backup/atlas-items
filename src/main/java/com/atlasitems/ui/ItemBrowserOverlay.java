package com.atlasitems.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.atlasitems.AtlasItemsClient;
import com.atlasitems.ModSettings;
import com.atlasitems.catalog.ItemCatalog;
import com.atlasitems.catalog.RecipeIndex;
import com.atlasitems.compat.AxiomCompat;
import com.atlasitems.compat.InventoryManagementCompat;
import com.atlasitems.mixin.AbstractContainerScreenAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class ItemBrowserOverlay {
    private static final int CELL = 18;
    private static final int SEARCH_H = 16;
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_PITCH_MIN = TAB_HEIGHT + 1;
    private static final int TAB_ARROW_H = 10;
    private static final int TAB_LABEL_MIN_W = 56;
    private static final int TAB_W = 22;
    private static final int BOTTOM_BTN_H = 16;
    private static final int WRENCH_BTN_W = 14;
    private static final int SETTINGS_BTN_W = 14;
    private static final int TOGGLE_W = 8;
    private static final int TOGGLE_H = 16;
    private static final int NARROW_TAB_COLUMN_W = 34;
    private static final int PANEL_CONTAINER_GAP = 2;
    private static final int PANEL_BEVEL_INSET = 1;
    private static final int TRACK_W = 5;
    private static final int TRACK_GAP = 0;
    private static final int THUMB_W = TRACK_W - 2;
    private static final int PANEL_SIDE_OVERHEAD = 2 + PANEL_BEVEL_INSET + TRACK_GAP + TRACK_W;
    private static final int MIN_PANEL_W = 48;
    private static final int AXIOM_EFFECTS_GAP = 8;
    private static final int RELOC_NONE = 0;
    private static final int RELOC_LEFT = 1;
    private static final int RELOC_RIGHT = 2;

    private static boolean tabsCollapsed;
    private static boolean wrenchMode;
    private static ViewState savedViewState;

    private static final class ViewState {
        ItemCatalog.Tab selectedTab;
        boolean minecraftExpanded;
        int tabScroll;
        int itemScrollRow;
        String query = "";
    }

    private final Minecraft mc;
    private final AbstractContainerScreen<?> screen;
    private final EditBox searchBox;
    private final ItemCatalog.Catalog catalog;
    private final UtilityOverlay utility;

    private ItemCatalog.Tab selectedTab;
    private int tabScroll;
    private int itemScrollRow;

    private String currentQuery = "";
    private ItemCatalog.Tab filteredTab;
    private String filteredQuery;
    private int filteredTabsRevision = -1;
    private List<ItemCatalog.Entry> filtered = List.of();

    private List<ItemCatalog.Tab> shownTabs = List.of();
    private int shownTabsRevision = -1;
    private boolean minecraftExpanded;
    private boolean shownTabsExpanded;

    private boolean handledPress;
    private boolean scrollbarDragging;
    private double scrollGrab;
    private int activeIndex = -1;
    private RecipePopup popup;
    private GuiGraphics popupGui;
    private int popupMouseX;
    private int popupMouseY;
    private List<Component> pendingOverlayTooltip;

    private boolean axiomButtonsPresent;
    private int axiomButtonsLeft;
    private int axiomButtonsRight;
    private final Set<AbstractWidget> hiddenInventoryButtons =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private static final class Layout {
        boolean visible;
        boolean panelOnLeft;
        boolean tabsCollapsed;
        int panelX;
        int panelY;
        int panelW;
        int panelH;
        int panelRight;
        int pad;
        Rect search;
        Rect wrenchBtn;
        Rect settingsBtn;
        int contentTop;
        int contentBottom;
        int tabBoxX;
        int tabBoxW;
        int tabBodyX;
        int tabBodyW;
        Rect tabsToggle;
        Rect tabUp;
        Rect tabDown;
        int tabViewportTop;
        int tabViewportBottom;
        int topTabTop;
        int topTabShown;
        int topTabPitch;
        int topTabSpan;
        int bottomTabTop;
        int bottomTabShown;
        int bottomTabPitch;
        int tabShown;
        int tabCapacity;
        int gridAreaLeft;
        int gridAreaRight;
        int gridLeft;
        int gridRight;
        int gridTop;
        int gridBottom;
        int cols;
        int rows;
        int trackX;
        int trackTop;
        int trackH;
    }

    public ItemBrowserOverlay(Minecraft mc, AbstractContainerScreen<?> screen) {
        this.mc = mc;
        this.screen = screen;
        this.catalog = ItemCatalog.get();
        boolean hasModTabs = hasVisibleModTabs();
        ViewState saved = savedViewState;
        boolean restored = saved != null && isKnownTab(saved.selectedTab);
        if (restored) {
            this.selectedTab = saved.selectedTab;
            this.minecraftExpanded = saved.minecraftExpanded;
            this.tabScroll = Math.max(0, saved.tabScroll);
            this.itemScrollRow = Math.max(0, saved.itemScrollRow);
        } else {
            this.minecraftExpanded = saved != null ? saved.minecraftExpanded : !hasModTabs;
            if (!hasModTabs) {
                this.minecraftExpanded = true;
            }
            this.selectedTab = this.minecraftExpanded && this.catalog.minecraftAllTab != null
                    ? this.catalog.minecraftAllTab
                    : this.catalog.allTab;
        }
        String query = restored && saved.query != null ? saved.query : "";
        this.searchBox = new EditBox(mc.font, 0, 0, 100, 12, Component.empty());
        this.searchBox.setBordered(false);
        this.searchBox.setMaxLength(80);
        this.searchBox.setValue(query);
        this.searchBox.setTextColor(0xFFFFFFFF);
        this.searchBox.setVisible(true);
        this.currentQuery = query;
        this.filtered = ItemCatalog.filter(this.selectedTab, this.currentQuery);
        this.filteredTab = this.selectedTab;
        this.filteredQuery = this.currentQuery;
        this.filteredTabsRevision = ModSettings.get().getTabRevision();
        this.utility = new UtilityOverlay(mc, screen);
    }

    private boolean isKnownTab(ItemCatalog.Tab tab) {
        if (tab == null) {
            return false;
        }
        if (tab == catalog.allTab || tab == catalog.minecraftAllTab) {
            return true;
        }
        return catalog.tabs.contains(tab) || catalog.minecraftCreativeTabs.contains(tab);
    }

    private void rememberViewState() {
        ViewState state = savedViewState;
        if (state == null) {
            state = new ViewState();
            savedViewState = state;
        }
        state.selectedTab = selectedTab;
        state.minecraftExpanded = minecraftExpanded;
        state.tabScroll = Math.max(0, tabScroll);
        state.itemScrollRow = Math.max(0, itemScrollRow);
        state.query = currentQuery == null ? "" : currentQuery;
    }

    public void onScreenClosed() {
        syncQuery();
        rememberViewState();
    }

    public boolean hasPopup() {
        return popup != null;
    }

    public void beforeRender() {
        Layout l = computeLayout();
        AxiomCompat.Result buttons = AxiomCompat.sync(screen, l.visible && l.panelOnLeft);
        axiomButtonsPresent = buttons.present;
        axiomButtonsLeft = buttons.left;
        axiomButtonsRight = buttons.right;
        InventoryManagementCompat.sync(screen, popup != null, hiddenInventoryButtons);
    }

    private int effectsRelocationMode() {
        Layout l = computeLayout();
        if (!l.visible) {
            return RELOC_NONE;
        }
        if (l.panelOnLeft) {
            return axiomButtonsPresent ? RELOC_RIGHT : RELOC_NONE;
        }
        int targetX = leftEffectsX();
        return targetX >= 0 ? RELOC_LEFT : RELOC_NONE;
    }

    private UtilityOverlay.PanelBlock panelBlock(Layout l) {
        if (!l.visible) {
            return UtilityOverlay.PanelBlock.NONE;
        }
        if (l.panelOnLeft) {
            int right = l.tabBodyX + l.tabBodyW;
            int rightMinX = 0;
            if (axiomButtonsPresent) {
                rightMinX = axiomButtonsRight + AXIOM_EFFECTS_GAP + 32 + PANEL_CONTAINER_GAP;
            }
            return new UtilityOverlay.PanelBlock(true, true, 0, right, rightMinX);
        }
        return new UtilityOverlay.PanelBlock(true, false, l.tabBodyX, screen.width, 0);
    }

    private int leftEffectsX() {
        if (axiomButtonsPresent) {
            return axiomButtonsLeft - AXIOM_EFFECTS_GAP - 32;
        }
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) screen;
        return acc.getLeftPos() - 2 - 32;
    }

    public int effectsColumnX(int vanillaX) {
        int mode = effectsRelocationMode();
        if (mode == RELOC_LEFT) {
            return leftEffectsX();
        }
        if (mode == RELOC_RIGHT) {
            return axiomButtonsRight + AXIOM_EFFECTS_GAP;
        }
        return vanillaX;
    }

    public int effectsAvailableWidth(int availableWidth) {
        return effectsRelocationMode() == RELOC_LEFT ? 32 : availableWidth;
    }


    private boolean hasVisibleModTabs() {
        ModSettings settings = ModSettings.get();
        for (ItemCatalog.Tab tab : catalog.tabs) {
            if (!tab.isAll && tab != catalog.minecraftTab && !settings.isTabHidden(tab.key)) {
                return true;
            }
        }
        return false;
    }

    private void ensureShownTabs() {
        ModSettings settings = ModSettings.get();
        int rev = settings.getTabRevision();
        ItemCatalog.Tab mcTab = catalog.minecraftTab;
        boolean hasModTabs = hasVisibleModTabs();
        if (!hasModTabs) {
            minecraftExpanded = true;
        }
        boolean canExpand = !hasModTabs || (mcTab != null && !settings.isTabHidden(mcTab.key));
        if (minecraftExpanded && !canExpand) {
            minecraftExpanded = false;
            if (catalog.isMinecraftCreativeTab(selectedTab) || selectedTab == mcTab
                    || selectedTab == catalog.minecraftAllTab) {
                selectedTab = catalog.allTab;
            }
            itemScrollRow = 0;
            filteredTab = null;
            tabScroll = 0;
        }
        if (shownTabsRevision == rev && shownTabsExpanded == minecraftExpanded
                && selectedTab != mcTab) {
            return;
        }
        List<ItemCatalog.Tab> list = new ArrayList<>(
                catalog.tabs.size() + catalog.minecraftCreativeTabs.size() + 1);
        if (minecraftExpanded) {
            ItemCatalog.Tab mcAll = catalog.minecraftAllTab;
            if (mcAll != null && !settings.isTabHidden(mcAll.key)) {
                list.add(mcAll);
            }
            if (hasModTabs && mcTab != null) {
                list.add(mcTab);
            }
            list.addAll(catalog.minecraftCreativeTabs);
        } else {
            for (ItemCatalog.Tab tab : catalog.tabs) {
                if (!settings.isTabHidden(tab.key)) {
                    list.add(tab);
                }
            }
        }
        shownTabs = List.copyOf(list);
        shownTabsRevision = rev;
        shownTabsExpanded = minecraftExpanded;
        if (selectedTab == mcTab || !shownTabs.contains(selectedTab)) {
            selectedTab = defaultTab(shownTabs);
            itemScrollRow = 0;
            filteredTab = null;
            tabScroll = 0;
        }
    }

    private ItemCatalog.Tab defaultTab(List<ItemCatalog.Tab> tabs) {
        for (ItemCatalog.Tab tab : tabs) {
            if (tab != catalog.minecraftTab) {
                return tab;
            }
        }
        if (minecraftExpanded && catalog.minecraftAllTab != null) {
            return catalog.minecraftAllTab;
        }
        return catalog.allTab;
    }

    static int maxFitColumns(int screenWidth, AbstractContainerScreen<?> container, boolean panelOnLeft) {
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) container;
        int imgW = acc.getImageWidth();
        int left = (screenWidth - imgW) / 2;
        int rawAvailable = panelOnLeft ? left - PANEL_CONTAINER_GAP
                : screenWidth - (left + imgW + PANEL_CONTAINER_GAP);
        if (rawAvailable < NARROW_TAB_COLUMN_W + MIN_PANEL_W) {
            return 0;
        }
        int maxPanelW = rawAvailable - NARROW_TAB_COLUMN_W;
        int maxUsableW = Math.max(CELL, maxPanelW - PANEL_SIDE_OVERHEAD);
        return Math.max(1, maxUsableW / CELL);
    }

    private Layout computeLayout() {
        Layout l = new Layout();
        ModSettings settings = ModSettings.get();
        if (!settings.isPanelVisible(AtlasItemsClient.currentGameType(mc))) {
            return hiddenLayout(l);
        }
        ensureShownTabs();
        int sw = screen.width;
        int sh = screen.height;
        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) (Object) screen;
        int left = acc.getLeftPos();
        int imgW = acc.getImageWidth();

        boolean panelOnLeft = settings.isPanelLeft();
        int rawAvailable = panelOnLeft ? left - PANEL_CONTAINER_GAP
                : sw - (left + imgW + PANEL_CONTAINER_GAP);
        if (rawAvailable < NARROW_TAB_COLUMN_W + MIN_PANEL_W) {
            return hiddenLayout(l);
        }

        l.panelOnLeft = panelOnLeft;
        int colsSetting = Mth.clamp(settings.getGridColumns(),
                ModSettings.MIN_GRID_COLUMNS, ModSettings.MAX_GRID_COLUMNS);
        int maxPanelW = rawAvailable - NARROW_TAB_COLUMN_W;
        int desiredPanelW = Math.max(MIN_PANEL_W, colsSetting * CELL + PANEL_SIDE_OVERHEAD);
        int panelW = Math.min(maxPanelW, desiredPanelW);
        l.panelW = panelW;
        if (panelOnLeft) {
            l.panelX = 0;
        } else {
            l.panelX = sw - panelW;
        }
        l.panelRight = l.panelX + panelW;
        int maxUsableW = Math.max(CELL, panelW - PANEL_SIDE_OVERHEAD);
        int maxFit = Math.max(1, maxUsableW / CELL);
        int cols = Math.min(colsSetting, maxFit);

        int tabW = TAB_W;
        l.tabBodyW = tabW;
        l.tabBodyX = panelOnLeft ? panelW : l.panelX - tabW;
        l.tabBoxX = l.tabBodyX;
        l.tabBoxW = tabW;

        int panelY = 2;
        int panelH = Math.max(60, sh - 4);
        int pad = panelW >= 200 ? 5 : (panelW >= 130 ? 4 : 2);

        l.visible = true;
        l.panelY = panelY;
        l.panelH = panelH;
        l.pad = pad;

        l.contentTop = panelY + 16;
        int searchY = panelY + panelH - 3 - SEARCH_H;
        l.search = new Rect(l.panelX + 3, searchY, panelW - 6, SEARCH_H);
        l.contentBottom = searchY - 4;

        if (panelOnLeft) {
            l.tabsToggle = new Rect(l.tabBodyX, searchY, TOGGLE_W, TOGGLE_H);
            l.settingsBtn = new Rect(l.tabBodyX + TOGGLE_W, searchY, SETTINGS_BTN_W, BOTTOM_BTN_H);
            l.wrenchBtn = new Rect(l.tabBodyX + TOGGLE_W + SETTINGS_BTN_W, searchY,
                    WRENCH_BTN_W, BOTTOM_BTN_H);
        } else {
            l.wrenchBtn = new Rect(l.tabBodyX - WRENCH_BTN_W, searchY, WRENCH_BTN_W, BOTTOM_BTN_H);
            l.settingsBtn = new Rect(l.tabBodyX, searchY, SETTINGS_BTN_W, BOTTOM_BTN_H);
            l.tabsToggle = new Rect(l.tabBodyX + SETTINGS_BTN_W, searchY, TOGGLE_W, TOGGLE_H);
        }

        l.tabsCollapsed = tabsCollapsed;
        int count = shownTabs.size();
        int topColumnTop = l.contentTop + TAB_ARROW_H;
        int arrowBottomTop = l.contentBottom - TAB_ARROW_H;
        int span = Math.max(0, arrowBottomTop - topColumnTop);
        int cap = tabCapacity(span, TAB_PITCH_MIN);
        l.tabUp = new Rect(l.tabBodyX, l.contentTop, l.tabBodyW, TAB_ARROW_H);
        l.tabDown = new Rect(l.tabBodyX, l.contentBottom - TAB_ARROW_H, l.tabBodyW, TAB_ARROW_H);
        l.tabViewportTop = l.contentTop;
        l.tabViewportBottom = l.contentBottom;

        int visibleCount = Math.min(cap, count);
        l.tabCapacity = cap;
        l.topTabShown = visibleCount;
        l.bottomTabShown = 0;
        l.tabShown = visibleCount;
        l.topTabTop = topColumnTop;
        l.topTabSpan = Math.max(0, span - TAB_HEIGHT);
        l.topTabPitch = visibleCount > 1 ? l.topTabSpan / (visibleCount - 1) : TAB_PITCH_MIN;
        if (visibleCount == 1) {
            l.topTabTop = topColumnTop + Math.max(0, (span - TAB_HEIGHT) / 2);
        }
        l.bottomTabPitch = l.topTabPitch;
        l.bottomTabTop = l.topTabTop;

        if (panelOnLeft) {
            l.trackX = l.panelX + 1;
            l.gridAreaLeft = l.trackX + TRACK_W + TRACK_GAP;
            l.gridAreaRight = l.panelRight - 1 - PANEL_BEVEL_INSET;
        } else {
            l.trackX = l.panelRight - 1 - TRACK_W;
            l.gridAreaLeft = l.panelX + 1 + PANEL_BEVEL_INSET;
            l.gridAreaRight = l.trackX - TRACK_GAP;
        }
        int usableW = Math.max(CELL, l.gridAreaRight - l.gridAreaLeft);
        int gridW = cols * CELL;
        l.cols = cols;
        l.gridLeft = l.gridAreaLeft + Math.max(0, (usableW - gridW) / 2);
        l.gridRight = l.gridLeft + gridW;

        int contentH = Math.max(CELL, l.contentBottom - l.contentTop);
        l.rows = Math.max(1, contentH / CELL);
        int gridH = l.rows * CELL;
        l.gridTop = l.contentTop + Math.max(0, (contentH - gridH) / 2);
        l.gridBottom = l.gridTop + gridH;
        l.trackTop = l.gridTop;
        l.trackH = gridH;

        searchBox.setX(l.search.x + 4);
        searchBox.setY(l.search.y + 2);
        searchBox.setWidth(Math.max(20, l.search.w - 20));
        return l;
    }

    private Layout hiddenLayout(Layout l) {
        if (popup != null) {
            dismissPopup();
        }
        l.visible = false;
        return l;
    }

    public boolean handlePanelToggleKey() {
        if (searchBox.isFocused()) {
            return false;
        }
        GuiEventListener focused = screen.getFocused();
        if (focused instanceof EditBox editBox && editBox.canConsumeInput()) {
            return false;
        }
        if (popup != null) {
            dismissPopup();
        }
        utility.closeMenu();
        AtlasItemsClient.togglePanel(mc);
        return true;
    }

    private static int tabCapacity(int areaH, int pitch) {
        if (areaH < TAB_HEIGHT) {
            return 0;
        }
        return (areaH - TAB_HEIGHT) / pitch + 1;
    }

    private static int topTabY(Layout l, int index) {
        if (l.topTabShown <= 1 || l.topTabSpan <= 0) {
            return l.topTabTop;
        }
        int denom = l.topTabShown - 1;
        return l.topTabTop + (index * l.topTabSpan + denom / 2) / denom;
    }

    private static int columnX(Layout l, int col) {
        return l.gridLeft + col * CELL;
    }

    private static boolean inTabColumn(Layout l, double mx, double my) {
        return !l.tabsCollapsed && mx >= l.tabBoxX && mx < l.tabBoxX + l.tabBoxW
                && my >= l.contentTop && my < l.contentBottom;
    }

    private static int tabBodyX(Layout l) {
        return l.tabBodyX;
    }

    private static int tabBodyW(Layout l) {
        return l.tabBodyW;
    }

    private static boolean inBrowser(Layout l, double mx, double my) {
        if (!l.visible) {
            return false;
        }
        boolean inPanel = mx >= l.panelX && mx < l.panelRight
                && my >= l.panelY && my < l.panelY + l.panelH;
        return inPanel || l.wrenchBtn.contains(mx, my) || l.settingsBtn.contains(mx, my)
                || l.tabsToggle.contains(mx, my) || inTabColumn(l, mx, my);
    }

    private Rect clearRect(Layout l) {
        if (searchBox.getValue().isEmpty()) {
            return null;
        }
        return new Rect(l.search.right() - 14, l.search.y + 2, 12, 12);
    }

    private int maxTabScroll(Layout l) {
        return Math.max(0, shownTabs.size() - l.tabCapacity);
    }

    private static int maxScrollRow(Layout l, int count) {
        int totalRows = (count + l.cols - 1) / l.cols;
        return Math.max(0, totalRows - l.rows);
    }

    private int tabIndexAt(Layout l, double mx, double my) {
        if (l.tabsCollapsed) {
            return -1;
        }
        int bodyX = tabBodyX(l);
        int bodyW = tabBodyW(l);
        if (mx < bodyX || mx >= bodyX + bodyW) {
            return -1;
        }
        for (int i = 0; i < l.topTabShown; i++) {
            int y = topTabY(l, i);
            if (my >= y && my < y + TAB_HEIGHT) {
                int idx = tabScroll + i;
                return idx >= 0 && idx < shownTabs.size() ? idx : -1;
            }
        }
        for (int j = 0; j < l.bottomTabShown; j++) {
            int y = l.bottomTabTop + j * l.bottomTabPitch;
            if (my >= y && my < y + TAB_HEIGHT) {
                int idx = tabScroll + l.topTabShown + j;
                return idx >= 0 && idx < shownTabs.size() ? idx : -1;
            }
        }
        return -1;
    }

    private int cellIndexAt(Layout l, double mx, double my) {
        if (mx < l.gridLeft || mx >= l.gridRight || my < l.gridTop || my >= l.gridBottom) {
            return -1;
        }
        int col = -1;
        for (int c = 0; c < l.cols; c++) {
            int x = columnX(l, c);
            if (mx >= x && mx < x + CELL) {
                col = c;
                break;
            }
        }
        if (col < 0) {
            return -1;
        }
        int row = (int) ((my - l.gridTop) / CELL);
        if (row < 0 || row >= l.rows) {
            return -1;
        }
        int idx = (itemScrollRow + row) * l.cols + col;
        return idx >= 0 && idx < filtered.size() ? idx : -1;
    }

    private void syncQuery() {
        String q = searchBox.getValue();
        if (!q.equals(currentQuery)) {
            currentQuery = q;
            itemScrollRow = 0;
        }
    }

    private void ensureFiltered(Layout l) {
        syncQuery();
        int rev = ModSettings.get().getTabRevision();
        if (filteredTab != selectedTab || !currentQuery.equals(filteredQuery) || filteredTabsRevision != rev) {
            filtered = ItemCatalog.filter(selectedTab, currentQuery);
            filteredTab = selectedTab;
            filteredQuery = currentQuery;
            filteredTabsRevision = rev;
            itemScrollRow = 0;
        }
        int maxRow = maxScrollRow(l, filtered.size());
        itemScrollRow = Mth.clamp(itemScrollRow, 0, maxRow);
    }

    private void selectTab(ItemCatalog.Tab tab) {
        if (tab == catalog.minecraftTab) {
            toggleMinecraftExpanded();
            return;
        }
        if (selectedTab != tab) {
            selectedTab = tab;
            itemScrollRow = 0;
            filteredTab = null;
            scrollbarDragging = false;
            Draw.click(mc);
        }
    }

    private void toggleMinecraftExpanded() {
        if (catalog.minecraftTab == null || !hasVisibleModTabs()) {
            return;
        }
        minecraftExpanded = !minecraftExpanded;
        tabScroll = 0;
        ensureShownTabs();
        Draw.click(mc);
    }

    private ItemStack expandedMinecraftIcon() {
        ModSettings settings = ModSettings.get();
        ItemStack fallback = null;
        for (ItemCatalog.Tab tab : catalog.tabs) {
            if (tab.isAll || tab == catalog.minecraftTab) {
                continue;
            }
            if (fallback == null) {
                fallback = tab.icon;
            }
            if (!settings.isTabHidden(tab.key)) {
                return tab.icon;
            }
        }
        if (fallback != null) {
            return fallback;
        }
        return catalog.minecraftTab != null ? catalog.minecraftTab.icon : ItemStack.EMPTY;
    }

    private boolean openPopup(int idx, ItemCatalog.Entry entry) {
        RecipeIndex.Index index = RecipeIndex.get(mc.level);
        List<RecipeIndex.RecipeView> recipes = index.recipesFor(entry.item);
        if (recipes.isEmpty()) {
            return false;
        }
        activeIndex = idx;
        utility.closeMenu();
        popup = new RecipePopup(mc, screen, entry.stack.copy(), recipes);
        InventoryManagementCompat.sync(screen, true, hiddenInventoryButtons);
        searchBox.setFocused(false);
        scrollbarDragging = false;
        Draw.click(mc);
        return true;
    }

    private void dismissPopup() {
        popup = null;
        activeIndex = -1;
        InventoryManagementCompat.sync(screen, false, hiddenInventoryButtons);
    }

    private void openSettings() {
        if (mc.screen != screen) {
            return;
        }
        scrollbarDragging = false;
        searchBox.setFocused(false);
        utility.closeMenu();
        Draw.click(mc);
        mc.setScreen(new SettingsScreen(screen));
    }

    private static int thumbHeight(Layout l, int maxRow) {
        int totalRows = l.rows + maxRow;
        int thumbH = (int) (l.trackH * (l.rows / (float) totalRows));
        return Math.min(l.trackH, Math.max(Math.min(15, l.trackH), thumbH));
    }

    private static int thumbY(Layout l, int row, int maxRow, int thumbH) {
        int range = l.trackH - thumbH;
        if (maxRow <= 0 || range <= 0) {
            return l.trackTop;
        }
        return l.trackTop + (int) Math.round(range * (row / (double) maxRow));
    }

    private void updateScrollFromMouse(Layout l, double mouseY) {
        int maxRow = maxScrollRow(l, filtered.size());
        if (maxRow <= 0) {
            itemScrollRow = 0;
            return;
        }
        int thumbH = thumbHeight(l, maxRow);
        int range = l.trackH - thumbH;
        double thumbTop = mouseY - scrollGrab;
        double t = range <= 0 ? 0.0 : (thumbTop - l.trackTop) / range;
        t = Math.max(0.0, Math.min(1.0, t));
        itemScrollRow = (int) Math.round(t * maxRow);
    }


    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        pendingOverlayTooltip = null;
        Layout l = computeLayout();
        UtilityOverlay.PanelBlock block = panelBlock(l);
        if (!l.visible) {
            popupGui = null;
            utility.render(gui, mouseX, mouseY, partialTick, block);
            utility.renderMenu(gui, mouseX, mouseY, block);
            List<Component> tooltip = utility.tooltipLines(mouseX, mouseY, block);
            drawOverlayTooltip(gui, mc.font, mouseX, mouseY, tooltip);
            return;
        }
        boolean modal = popup != null;
        if (modal) {
            popupGui = gui;
            popupMouseX = mouseX;
            popupMouseY = mouseY;
        } else {
            popupGui = null;
        }
        ensureFiltered(l);
        if (!modal && scrollbarDragging) {
            updateScrollFromMouse(l, mouseY);
        }
        tabScroll = Mth.clamp(tabScroll, 0, maxTabScroll(l));
        rememberViewState();
        Font font = mc.font;

        drawPanel(gui, l);
        drawTitle(gui, l, font);
        drawWrenchButton(gui, l, mouseX, mouseY);
        drawSettingsButton(gui, l, mouseX, mouseY);
        drawSearch(gui, l, font, mouseX, mouseY, partialTick);
        drawTabs(gui, l, font, mouseX, mouseY);
        drawTabsToggle(gui, l, mouseX, mouseY);
        int hovered = drawGrid(gui, l, font, mouseX, mouseY);
        utility.render(gui, mouseX, mouseY, partialTick, block);
        utility.renderMenu(gui, mouseX, mouseY, block);

        List<Component> tooltip = overlayTooltipLines(l, hovered, mouseX, mouseY, block, modal);
        if (modal) {
            pendingOverlayTooltip = tooltip;
        } else {
            drawOverlayTooltip(gui, font, mouseX, mouseY, tooltip);
        }
    }

    public boolean renderPopupOnTop() {
        GuiGraphics gui = popupGui;
        popupGui = null;
        List<Component> overlayTooltip = pendingOverlayTooltip;
        pendingOverlayTooltip = null;
        if (gui == null || popup == null) {
            return false;
        }
        int mouseX = popupMouseX;
        int mouseY = popupMouseY;
        gui.pose().pushPose();
        gui.pose().translate(0.0F, 0.0F, 500.0F);
        AtlasItemsClient.setRenderingPopup(true);
        try {
            popup.render(gui, mouseX, mouseY);
        } finally {
            AtlasItemsClient.setRenderingPopup(false);
            gui.pose().popPose();
        }
        if (overlayTooltip != null && !overlayTooltip.isEmpty()) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 1000.0F);
            try {
                drawOverlayTooltip(gui, mc.font, mouseX, mouseY, overlayTooltip);
            } finally {
                gui.pose().popPose();
            }
        }
        gui.flush();
        return true;
    }

    private int selectedTabY(Layout l) {
        if (l.tabsCollapsed) {
            return -1;
        }
        for (int i = 0; i < l.topTabShown; i++) {
            int idx = tabScroll + i;
            if (idx >= 0 && idx < shownTabs.size() && shownTabs.get(idx) == selectedTab) {
                return topTabY(l, i);
            }
        }
        for (int j = 0; j < l.bottomTabShown; j++) {
            int idx = tabScroll + l.topTabShown + j;
            if (idx >= 0 && idx < shownTabs.size() && shownTabs.get(idx) == selectedTab) {
                return l.bottomTabTop + j * l.bottomTabPitch;
            }
        }
        return -1;
    }

    private static boolean transparentTheme() {
        return ModSettings.get().getTheme() == ModSettings.Theme.TRANSPARENT;
    }

    private static final int TRANSPARENT_BAR_BG = 0x66000000;
    private static final int TRANSPARENT_TAB_BG = 0x66000000;
    private static final int TRANSPARENT_TAB_HOVER_BG = 0x59FFFFFF;
    private static final int TRANSPARENT_TAB_ACTIVE_BG = 0x99FFFFFF;
    private static final int TRANSPARENT_CELL_ACTIVE_BG = 0x55FFFFFF;
    private static final int TRANSPARENT_CELL_ACTIVE_BORDER = 0x99FFFFFF;

    private void drawPanel(GuiGraphics gui, Layout l) {
        if (transparentTheme()) {
            return;
        }
        int seamY = selectedTabY(l);
        int face = Draw.palette().panelFace;
        if (seamY >= 0) {
            int seamTop = seamY + 1;
            int seamBottom = seamY + TAB_HEIGHT - 1;
            if (l.panelOnLeft) {
                Draw.panelOpenRight(gui, l.panelX, l.panelY, l.panelW, l.panelH, face, seamTop, seamBottom);
            } else {
                Draw.panelOpenLeft(gui, l.panelX, l.panelY, l.panelW, l.panelH, face, seamTop, seamBottom);
            }
        } else {
            Draw.panel(gui, l.panelX, l.panelY, l.panelW, l.panelH, face);
        }
    }

    private void drawTitle(GuiGraphics gui, Layout l, Font font) {
        Draw.Palette p = Draw.palette();
        float centerX = (l.gridAreaLeft + l.gridAreaRight) / 2.0F;
        int maxW = Math.max(8, (int) (2.0F * Math.min(centerX - (l.panelX + 3),
                (l.panelRight - 3) - centerX)));
        String title = selectedTab.plainName();
        int fullW = font.width(title);
        float scale = 1.0F;
        if (fullW > maxW) {
            scale = Math.max(0.55F, maxW / (float) fullW);
        }
        if (font.width(title) * scale > maxW) {
            int avail = Math.max(8, (int) (maxW / scale) - font.width("..."));
            title = font.plainSubstrByWidth(title, avail) + "...";
        }
        int titleW = font.width(title);
        int titleY = l.panelY + 8;
        boolean transparent = transparentTheme();
        int titleColor = transparent ? 0xFFFFFFFF : p.textPrimary;
        boolean titleShadow = transparent;
        if (scale >= 1.0F) {
            int x = Math.round(centerX - titleW / 2.0F);
            gui.drawString(font, title, x, titleY, titleColor, titleShadow);
            return;
        }
        float textW = titleW * scale;
        float x = centerX - textW / 2.0F;
        float y = titleY + (8.0F - 8.0F * scale) / 2.0F;
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0.0F);
        gui.pose().scale(scale, scale, 1.0F);
        gui.drawString(font, title, 0, 0, titleColor, titleShadow);
        gui.pose().popPose();
    }

    private void drawWrenchButton(GuiGraphics gui, Layout l, int mouseX, int mouseY) {
        Rect r = l.wrenchBtn;
        boolean enabled = canUseWrenchPickup();
        boolean hov = enabled && r.contains(mouseX, mouseY);
        Draw.button(gui, r.x, r.y, r.w, r.h, hov, enabled);
        Draw.wrench(gui, r.x + (r.w - 8) / 2, r.y + (r.h - 8) / 2, wrenchActive(), enabled);
    }

    private void drawSettingsButton(GuiGraphics gui, Layout l, int mouseX, int mouseY) {
        Rect r = l.settingsBtn;
        boolean hov = r.contains(mouseX, mouseY);
        Draw.button(gui, r.x, r.y, r.w, r.h, hov, true);
        Draw.gear(gui, r.x + (r.w - 8) / 2, r.y + (r.h - 8) / 2);
    }

    private void drawSearch(GuiGraphics gui, Layout l, Font font, int mouseX, int mouseY, float partialTick) {
        Rect bar = l.search;
        Draw.Palette p = Draw.palette();
        boolean focused = searchBox.isFocused();
        boolean transparent = transparentTheme();
        if (transparent) {
            gui.fill(bar.x, bar.y, bar.x + bar.w, bar.y + bar.h, TRANSPARENT_BAR_BG);
        } else {
            Draw.field(gui, bar.x, bar.y, bar.w, bar.h);
        }
        searchBox.render(gui, mouseX, mouseY, partialTick);
        if (searchBox.getValue().isEmpty() && !focused) {
            float scale = 0.75F;
            int maxUnscaled = Math.max(10, (int) ((bar.w - 8) / scale));
            String hint = font.plainSubstrByWidth(
                    Component.translatable("atlasitems.search.hint").getString(), maxUnscaled);
            float y = bar.y + (bar.h - 8.0F * scale) / 2.0F;
            gui.pose().pushPose();
            gui.pose().translate(bar.x + 4.0F, y, 0.0F);
            gui.pose().scale(scale, scale, 1.0F);
            gui.drawString(font, hint, 0, 0, transparent ? 0xFFE0E0E0 : p.searchHint, transparent);
            gui.pose().popPose();
        }
        Rect clear = clearRect(l);
        if (clear != null) {
            boolean hov = clear.contains(mouseX, mouseY);
            Draw.button(gui, clear.x, clear.y, clear.w, clear.h, hov, true);
            Draw.cross(gui, clear.x + 3, clear.y + 3);
        }
    }

    private void drawTabs(GuiGraphics gui, Layout l, Font font, int mouseX, int mouseY) {
        if (l.tabsCollapsed) {
            return;
        }
        int maxTabScroll = maxTabScroll(l);
        drawTabArrow(gui, l.tabUp, true, tabScroll > 0, mouseX, mouseY);
        drawTabArrow(gui, l.tabDown, false, tabScroll < maxTabScroll, mouseX, mouseY);

        gui.enableScissor(l.tabBoxX, l.tabViewportTop, l.tabBoxX + l.tabBoxW, l.tabViewportBottom);
        for (int i = 0; i < l.topTabShown; i++) {
            int idx = tabScroll + i;
            if (idx >= shownTabs.size()) {
                break;
            }
            int y = topTabY(l, i);
            drawTab(gui, l, font, shownTabs.get(idx), y, mouseX, mouseY);
        }
        for (int j = 0; j < l.bottomTabShown; j++) {
            int idx = tabScroll + l.topTabShown + j;
            if (idx >= shownTabs.size()) {
                break;
            }
            int y = l.bottomTabTop + j * l.bottomTabPitch;
            drawTab(gui, l, font, shownTabs.get(idx), y, mouseX, mouseY);
        }
        gui.disableScissor();
    }

    private void drawTab(GuiGraphics gui, Layout l, Font font, ItemCatalog.Tab tab, int y, int mouseX, int mouseY) {
        Draw.Palette p = Draw.palette();
        int x = tabBodyX(l);
        int w = tabBodyW(l);
        boolean sel = tab == selectedTab;
        boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + TAB_HEIGHT;
        int face = sel ? p.activeTabFace : hov ? p.tabHoverFace : p.tabFace;
        boolean transparent = transparentTheme();
        if (transparent) {
            int bg = sel ? TRANSPARENT_TAB_ACTIVE_BG : hov ? TRANSPARENT_TAB_HOVER_BG : TRANSPARENT_TAB_BG;
            gui.fill(x, y, x + w, y + TAB_HEIGHT, bg);
        } else if (sel) {
            if (l.panelOnLeft) {
                Draw.tab(gui, x, y, w, TAB_HEIGHT, face, true, false, y + 1, y + TAB_HEIGHT - 1);
            } else {
                Draw.tab(gui, x, y, w, TAB_HEIGHT, face, false, true, y + 1, y + TAB_HEIGHT - 1);
            }
        } else {
            Draw.tab(gui, x, y, w, TAB_HEIGHT, face, false, false, 0, 0);
        }
        int iconX = x + (w <= TAB_W ? (w - 16) / 2 : 4);
        int iconY = y + (TAB_HEIGHT - 16) / 2;
        ItemStack icon = tab == catalog.minecraftTab && minecraftExpanded
                ? expandedMinecraftIcon()
                : tab.icon;
        gui.renderItem(icon, iconX, iconY);
        if (w >= TAB_LABEL_MIN_W) {
            String name = font.plainSubstrByWidth(tabLabel(tab).getString(), Math.max(8, w - 26));
            gui.drawString(font, name, x + 23, y + (TAB_HEIGHT - 8) / 2,
                    transparent ? (sel ? 0xFF202020 : 0xFFFFFFFF)
                            : sel ? p.tabTextSelected : p.tabTextNormal,
                    !sel);
        }
    }

    private Component tabLabel(ItemCatalog.Tab tab) {
        if (tab == catalog.minecraftTab && minecraftExpanded) {
            return Component.translatable("atlasitems.tab.minecraft.mods");
        }
        return tab.name;
    }

    private void drawTabsToggle(GuiGraphics gui, Layout l, int mouseX, int mouseY) {
        Rect r = l.tabsToggle;
        boolean hov = r.contains(mouseX, mouseY);
        Draw.button(gui, r.x, r.y, r.w, r.h, hov, true);
        int cx = r.x + r.w / 2;
        int cy = r.y + r.h / 2;
        boolean pointRight = l.panelOnLeft ? tabsCollapsed : !tabsCollapsed;
        Draw.tabsToggleArrow(gui, cx, cy, pointRight);
    }

    private static void drawTabArrow(GuiGraphics gui, Rect r, boolean up, boolean enabled, int mouseX, int mouseY) {
        boolean hov = enabled && r.contains(mouseX, mouseY);
        Draw.button(gui, r.x, r.y, r.w, r.h, hov, enabled);
        int cx = r.x + r.w / 2;
        int cy = r.y + r.h / 2;
        Draw.tabArrow(gui, cx, cy, up, enabled);
    }

    private int drawGrid(GuiGraphics gui, Layout l, Font font, int mouseX, int mouseY) {
        Draw.Palette p = Draw.palette();
        boolean transparent = transparentTheme();
        int maxRow = maxScrollRow(l, filtered.size());
        if (!transparent) {
            Draw.track(gui, l.trackX, l.trackTop, TRACK_W, l.trackH);
        }
        if (filtered.isEmpty()) {
            int cx = (l.gridAreaLeft + l.gridAreaRight) / 2;
            int cy = l.gridTop + (l.gridBottom - l.gridTop) / 2;
            int maxW = Math.max(10, l.gridAreaRight - l.gridAreaLeft);
            String empty = Component.translatable("atlasitems.empty").getString();
            float scale = Math.min(1.0F, (float) maxW / Math.max(1, font.width(empty)));
            gui.pose().pushPose();
            gui.pose().translate(cx, cy, 0.0F);
            gui.pose().scale(scale, scale, 1.0F);
            gui.drawString(font, empty, -font.width(empty) / 2, -4,
                    transparent ? 0xFFFFFFFF : p.textPrimary, transparent);
            gui.pose().popPose();
            return -1;
        }
        int hovered = cellIndexAt(l, mouseX, mouseY);
        gui.enableScissor(l.gridLeft, l.gridTop, l.gridRight, l.gridBottom);
        int start = itemScrollRow * l.cols;
        for (int row = 0; row < l.rows; row++) {
            for (int col = 0; col < l.cols; col++) {
                int idx = start + row * l.cols + col;
                if (idx >= filtered.size()) {
                    break;
                }
                int x = columnX(l, col);
                int y = l.gridTop + row * CELL;
                if (!transparent) {
                    Draw.slot(gui, x, y);
                }
                if (idx == activeIndex) {
                    if (transparent) {
                        gui.fill(x, y, x + CELL, y + CELL, TRANSPARENT_CELL_ACTIVE_BG);
                        gui.fill(x, y, x + CELL, y + 1, TRANSPARENT_CELL_ACTIVE_BORDER);
                        gui.fill(x, y + CELL - 1, x + CELL, y + CELL, TRANSPARENT_CELL_ACTIVE_BORDER);
                        gui.fill(x, y, x + 1, y + CELL, TRANSPARENT_CELL_ACTIVE_BORDER);
                        gui.fill(x + CELL - 1, y, x + CELL, y + CELL, TRANSPARENT_CELL_ACTIVE_BORDER);
                    } else {
                        Draw.activeHighlight(gui, x, y);
                    }
                }
                ItemStack stack = filtered.get(idx).stack;
                gui.renderItem(stack, x + 1, y + 1);
                gui.renderItemDecorations(font, stack, x + 1, y + 1);
                if (idx == hovered && idx != activeIndex) {
                    Draw.highlight(gui, x, y);
                }
            }
        }
        gui.disableScissor();

        if (maxRow > 0) {
            int thumbH = thumbHeight(l, maxRow);
            int thumbY = thumbY(l, itemScrollRow, maxRow, thumbH);
            Draw.thumb(gui, l.trackX + 1, thumbY, THUMB_W, thumbH, scrollbarDragging);
        }
        return hovered;
    }

    private List<Component> overlayTooltipLines(Layout l, int hovered, int mouseX, int mouseY,
            UtilityOverlay.PanelBlock block, boolean modal) {
        if (hovered >= 0) {
            ItemCatalog.Entry entry = filtered.get(hovered);
            List<Component> lines = new ArrayList<>();
            lines.add(entry.stack.getHoverName().copy());
            lines.add(entry.tab.name.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (mc.options.advancedItemTooltips) {
                lines.add(Component.literal(entry.id).withStyle(ChatFormatting.DARK_GRAY));
            }
            return lines;
        }
        if (!modal) {
            List<Component> extra = utility.tooltipLines(mouseX, mouseY, block);
            if (extra != null) {
                return extra;
            }
        }
        return controlTooltipLines(l, mouseX, mouseY);
    }

    private List<Component> controlTooltipLines(Layout l, int mouseX, int mouseY) {
        if (l.wrenchBtn.contains(mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("atlasitems.wrench.tooltip"));
            if (!canUseWrenchPickup()) {
                lines.add(Component.translatable("atlasitems.wrench.creative_required")
                        .withStyle(ChatFormatting.RED));
            } else if (wrenchActive()) {
                lines.add(Component.translatable("atlasitems.wrench.tooltip.active")
                        .withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
        if (l.settingsBtn.contains(mouseX, mouseY)) {
            return List.of(Component.translatable("atlasitems.settings.open"));
        }
        if (l.tabsToggle.contains(mouseX, mouseY)) {
            return List.of(Component.translatable(
                    l.tabsCollapsed ? "atlasitems.tabs.show" : "atlasitems.tabs.hide"));
        }
        int tabIdx = tabIndexAt(l, mouseX, mouseY);
        if (tabIdx >= 0) {
            ItemCatalog.Tab tab = shownTabs.get(tabIdx);
            return List.of(tabLabel(tab).copy().withStyle(ChatFormatting.WHITE));
        }
        Rect clear = clearRect(l);
        if (clear != null && clear.contains(mouseX, mouseY)) {
            return List.of(Component.translatable("atlasitems.search.clear"));
        }
        return null;
    }

    private void drawOverlayTooltip(GuiGraphics gui, Font font, int mouseX, int mouseY,
            List<Component> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        AtlasItemsClient.setRenderingOverlayTooltip(true);
        try {
            gui.renderComponentTooltip(font, lines, mouseX, mouseY);
        } finally {
            AtlasItemsClient.setRenderingOverlayTooltip(false);
        }
    }


    public boolean clicked(double mx, double my, int button) {
        Layout l = computeLayout();
        if (popup == null && l.visible && wrenchActive() && inBrowser(l, mx, my) && hasCarriedItem()) {
            ensureFiltered(l);
            int idx = cellIndexAt(l, mx, my);
            boolean keepCarriedClick = idx >= 0 && (button == 1
                    || (button == 0
                            && ItemStack.isSameItemSameTags(screen.getMenu().getCarried(), filtered.get(idx).stack)));
            if (!keepCarriedClick) {
                clearCarried();
                handledPress = true;
                Draw.click(mc);
                return true;
            }
        }
        if (popup != null) {
            if (!popup.containsPoint(mx, my) && l.visible) {
                ensureFiltered(l);
                int idx = cellIndexAt(l, mx, my);
                if (idx >= 0) {
                    if (button == 0 || (button == 1 && wrenchActive())) {
                        if (wrenchActive() && button == 0) {
                            takeItemFromPanel(filtered.get(idx), Screen.hasShiftDown());
                        } else if (idx == activeIndex) {
                            dismissPopup();
                            Draw.click(mc);
                        } else if (!openPopup(idx, filtered.get(idx))) {
                            dismissPopup();
                        }
                    }
                    handledPress = true;
                    return true;
                }
            }
            popup.mouseClicked(mx, my, button);
            if (popup.isClosed()) {
                dismissPopup();
            }
            handledPress = true;
            return true;
        }
        if (utility.clicked(mx, my, button, panelBlock(l))) {
            if (searchBox.isFocused()) {
                searchBox.setFocused(false);
            }
            handledPress = true;
            return true;
        }
        if (!inBrowser(l, mx, my)) {
            if (searchBox.isFocused()) {
                searchBox.setFocused(false);
            }
            handledPress = false;
            return false;
        }
        handledPress = true;
        if (button == 0) {
            Rect clear = clearRect(l);
            if (clear != null && clear.contains(mx, my)) {
                searchBox.setValue("");
                searchBox.setFocused(true);
                Draw.click(mc);
                return true;
            }
        }
        if (l.search.contains(mx, my)) {
            if (button == 0) {
                searchBox.setFocused(true);
                searchBox.mouseClicked(mx, my, button);
            }
            return true;
        }
        if (searchBox.isFocused()) {
            searchBox.setFocused(false);
        }
        ensureFiltered(l);
        tabScroll = Mth.clamp(tabScroll, 0, maxTabScroll(l));
        if (l.wrenchBtn.contains(mx, my)) {
            if (button == 0 && canUseWrenchPickup()) {
                wrenchMode = !wrenchMode;
                Draw.click(mc);
            }
            return true;
        }
        if (l.settingsBtn.contains(mx, my)) {
            if (button == 0) {
                openSettings();
            }
            return true;
        }
        if (l.tabsToggle.contains(mx, my)) {
            if (button == 0) {
                tabsCollapsed = !tabsCollapsed;
                Draw.click(mc);
            }
            return true;
        }
        if (!l.tabsCollapsed) {
            if (l.tabUp.contains(mx, my) || l.tabDown.contains(mx, my)) {
                if (button == 0 || button == 1) {
                    int dir = l.tabUp.contains(mx, my) ? -1 : 1;
                    int maxScroll = maxTabScroll(l);
                    int next = Mth.clamp(tabScroll + dir, 0, maxScroll);
                    if (next != tabScroll) {
                        tabScroll = next;
                        Draw.click(mc);
                    }
                }
                return true;
            }
            int tabIdx = tabIndexAt(l, mx, my);
            if (tabIdx >= 0) {
                if (button == 0) {
                    ItemCatalog.Tab tab = shownTabs.get(tabIdx);
                    if (tab == catalog.minecraftTab) {
                        toggleMinecraftExpanded();
                    } else {
                        selectTab(tab);
                    }
                }
                return true;
            }
        }
        int idx = cellIndexAt(l, mx, my);
        if (idx >= 0) {
            if (wrenchActive()) {
                if (button == 0) {
                    takeItemFromPanel(filtered.get(idx), Screen.hasShiftDown());
                } else if (button == 1) {
                    openPopup(idx, filtered.get(idx));
                }
            } else if (button == 0) {
                openPopup(idx, filtered.get(idx));
            }
            return true;
        }
        if (button == 0 && mx >= l.trackX - 2 && mx <= l.trackX + TRACK_W + 2
                && my >= l.trackTop && my <= l.trackTop + l.trackH) {
            int maxRow = maxScrollRow(l, filtered.size());
            if (maxRow > 0) {
                int thumbH = thumbHeight(l, maxRow);
                int thumbY = thumbY(l, itemScrollRow, maxRow, thumbH);
                if (my >= thumbY && my < thumbY + thumbH) {
                    scrollGrab = my - thumbY;
                } else {
                    scrollGrab = thumbH / 2.0;
                    updateScrollFromMouse(l, my);
                }
                scrollbarDragging = true;
            }
            return true;
        }
        return true;
    }

    public boolean released(double mx, double my, int button) {
        boolean consume = handledPress || scrollbarDragging || popup != null;
        handledPress = false;
        scrollbarDragging = false;
        return consume;
    }

    private boolean canUseWrenchPickup() {
        return mc.player != null && mc.gameMode != null && mc.player.isCreative();
    }

    private boolean wrenchActive() {
        return wrenchMode && canUseWrenchPickup();
    }

    private boolean hasCarriedItem() {
        if (mc.player == null) {
            return false;
        }
        AbstractContainerMenu menu = screen.getMenu();
        return menu != null && !menu.getCarried().isEmpty();
    }

    private void clearCarried() {
        AbstractContainerMenu menu = screen.getMenu();
        if (menu != null) {
            menu.setCarried(ItemStack.EMPTY);
        }
    }

    public boolean shouldClearDrop(double mx, double my) {
        if (!wrenchActive() || mc.player == null) {
            return false;
        }
        Layout l = computeLayout();
        if (!l.visible || !inBrowser(l, mx, my)) {
            return false;
        }
        return hasCarriedItem();
    }

    public void clearCarriedDrop() {
        clearCarried();
    }

    private void takeItemFromPanel(ItemCatalog.Entry entry, boolean fullStack) {
        if (!canUseWrenchPickup() || entry.stack.isEmpty()) {
            return;
        }
        AbstractContainerMenu menu = screen.getMenu();
        if (menu == null) {
            return;
        }
        ItemStack source = entry.stack;
        ItemStack carried = menu.getCarried();
        int max = source.getMaxStackSize();
        if (carried.isEmpty()) {
            int count = fullStack ? max : Math.min(max, source.getCount());
            menu.setCarried(source.copyWithCount(Math.max(1, count)));
        } else if (ItemStack.isSameItemSameTags(carried, source)) {
            if (fullStack) {
                carried.setCount(max);
            } else if (carried.getCount() < max) {
                carried.grow(1);
            }
        }
        Draw.click(mc);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        Layout l = computeLayout();
        if (!l.visible) {
            handledPress = false;
            scrollbarDragging = false;
            return false;
        }
        if (popup != null) {
            return true;
        }
        if (scrollbarDragging && button == 0) {
            ensureFiltered(l);
            updateScrollFromMouse(l, mouseY);
            return true;
        }
        return handledPress;
    }

    public boolean scrolled(double mx, double my, double horizontal, double vertical) {
        Layout l = computeLayout();
        if (popup != null) {
            popup.mouseScrolled(mx, my, vertical);
            return true;
        }
        if (utility.isMenuOpen()) {
            return true;
        }
        if (!inBrowser(l, mx, my)) {
            return false;
        }
        if (vertical == 0) {
            return true;
        }
        int dir = (int) Math.signum(vertical);
        if (inTabColumn(l, mx, my)) {
            tabScroll = Mth.clamp(tabScroll - dir, 0, maxTabScroll(l));
        } else {
            ensureFiltered(l);
            int maxRow = maxScrollRow(l, filtered.size());
            itemScrollRow = Mth.clamp(itemScrollRow - dir, 0, maxRow);
        }
        return true;
    }

    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (popup != null) {
            popup.keyPressed(key, scancode, modifiers);
            if (popup.isClosed()) {
                dismissPopup();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && utility.closeMenu()) {
            return true;
        }
        if (searchBox.isFocused()) {
            if (!computeLayout().visible) {
                searchBox.setFocused(false);
                return false;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                searchBox.setFocused(false);
                return true;
            }
            searchBox.keyPressed(key, scancode, modifiers);
            return true;
        }
        return false;
    }

    public boolean charTyped(int codepoint, int modifiers) {
        if (popup != null) {
            return true;
        }
        if (searchBox.isFocused()) {
            if (codepoint >= 32 && codepoint <= 0xFFFF) {
                searchBox.charTyped((char) codepoint, modifiers);
            }
            return true;
        }
        return false;
    }
}
