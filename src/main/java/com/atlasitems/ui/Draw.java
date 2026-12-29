package com.atlasitems.ui;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

final class Draw {
    static final class Palette {
        final int panelFace;
        final int panelLight;
        final int panelShadow;
        final int panelLine;
        final int slotFace;
        final int slotDark;
        final int slotLight;
        final int fieldFace;
        final int fieldDark;
        final int fieldLight;
        final int trackFace;
        final int trackDark;
        final int trackLight;
        final int thumbFace;
        final int thumbDraggingFace;
        final int thumbStripe;
        final int thumbDraggingStripe;
        final int thumbLight;
        final int thumbDraggingLight;
        final int thumbShadow;
        final int activeTabFace;
        final int tabFace;
        final int tabHoverFace;
        final int textPrimary;
        final int textMuted;
        final int searchHint;
        final int tabTextSelected;
        final int tabTextNormal;
        final int backdrop;
        final int buttonText;
        final int buttonTextDisabled;
        final int textShadow;
        final int menuFace;
        final int menuLine;
        final int accent;

        Palette(int panelFace, int panelLight, int panelShadow, int panelLine,
                int slotFace, int slotDark, int slotLight,
                int fieldFace, int fieldDark, int fieldLight,
                int trackFace, int trackDark, int trackLight,
                int thumbFace, int thumbDraggingFace, int thumbStripe, int thumbDraggingStripe,
                int thumbLight, int thumbDraggingLight, int thumbShadow,
                int activeTabFace, int tabFace, int tabHoverFace,
                int textPrimary, int textMuted, int searchHint,
                int tabTextSelected, int tabTextNormal, int backdrop,
                int buttonText, int buttonTextDisabled, int textShadow,
                int menuFace, int menuLine, int accent) {
            this.panelFace = panelFace;
            this.panelLight = panelLight;
            this.panelShadow = panelShadow;
            this.panelLine = panelLine;
            this.slotFace = slotFace;
            this.slotDark = slotDark;
            this.slotLight = slotLight;
            this.fieldFace = fieldFace;
            this.fieldDark = fieldDark;
            this.fieldLight = fieldLight;
            this.trackFace = trackFace;
            this.trackDark = trackDark;
            this.trackLight = trackLight;
            this.thumbFace = thumbFace;
            this.thumbDraggingFace = thumbDraggingFace;
            this.thumbStripe = thumbStripe;
            this.thumbDraggingStripe = thumbDraggingStripe;
            this.thumbLight = thumbLight;
            this.thumbDraggingLight = thumbDraggingLight;
            this.thumbShadow = thumbShadow;
            this.activeTabFace = activeTabFace;
            this.tabFace = tabFace;
            this.tabHoverFace = tabHoverFace;
            this.textPrimary = textPrimary;
            this.textMuted = textMuted;
            this.searchHint = searchHint;
            this.tabTextSelected = tabTextSelected;
            this.tabTextNormal = tabTextNormal;
            this.backdrop = backdrop;
            this.buttonText = buttonText;
            this.buttonTextDisabled = buttonTextDisabled;
            this.textShadow = textShadow;
            this.menuFace = menuFace;
            this.menuLine = menuLine;
            this.accent = accent;
        }
    }

    private static final Palette STANDARD = new Palette(
            0xFFC6C6C6, 0xFFFFFFFF, 0xFF555555, 0xFF000000,
            0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF,
            0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF,
            0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF,
            0xFFC6C6C6, 0xFFB0B0B0, 0xFF8B8B8B, 0xFF7A7A7A,
            0xFFFFFFFF, 0xFFD8D8D8, 0xFF555555,
            0xFFC6C6C6, 0xFF8B8B8B, 0xFF9E9E9E,
            0xFF404040, 0xFF555555, 0xFF555555,
            0xFF404040, 0xFFFFFFFF, 0x90000000,
            0xFFFFFFFF, 0xFFA0A0A0, 0xFF3F3F3F,
            0xFFC6C6C6, 0xFF000000, 0xFF006E00);

    private static final ResourceLocation WIDGETS =
            new ResourceLocation("minecraft", "textures/gui/widgets.png");

    private static final ResourceLocation PANEL = gui("panel");
    private static final ResourceLocation FIELD = gui("field");
    private static final ResourceLocation TRACK = gui("track");
    private static final ResourceLocation MENU = gui("menu");

    private static final ResourceLocation TAB_NARROW_NORMAL = gui("tab_narrow_normal");
    private static final ResourceLocation TAB_NARROW_HOVER = gui("tab_narrow_hover");
    private static final ResourceLocation TAB_NARROW_ACTIVE_LEFT = gui("tab_narrow_active_left");
    private static final ResourceLocation TAB_NARROW_ACTIVE_RIGHT = gui("tab_narrow_active_right");
    private static final ResourceLocation TAB_WIDE_NORMAL = gui("tab_wide_normal");
    private static final ResourceLocation TAB_WIDE_HOVER = gui("tab_wide_hover");
    private static final ResourceLocation TAB_WIDE_ACTIVE_LEFT = gui("tab_wide_active_left");
    private static final ResourceLocation TAB_WIDE_ACTIVE_RIGHT = gui("tab_wide_active_right");

    private static final ResourceLocation SLOT = gui("slot");
    private static final ResourceLocation SLOT_HIGHLIGHT = gui("slot_highlight");
    private static final ResourceLocation SLOT_ACTIVE = gui("slot_active");
    private static final ResourceLocation THUMB_NARROW_NORMAL = gui("thumb_narrow_normal");
    private static final ResourceLocation THUMB_NARROW_DRAGGING = gui("thumb_narrow_dragging");
    private static final ResourceLocation THUMB_WIDE_NORMAL = gui("thumb_wide_normal");
    private static final ResourceLocation THUMB_WIDE_DRAGGING = gui("thumb_wide_dragging");

    private static final ResourceLocation CHECKBOX_OFF = gui("checkbox_off");
    private static final ResourceLocation CHECKBOX_ON = gui("checkbox_on");

    private static final ResourceLocation ICON_GEAR = gui("icon_gear");
    private static final ResourceLocation ICON_WRENCH = gui("icon_wrench");
    private static final ResourceLocation ICON_CROSS = gui("icon_cross");
    private static final ResourceLocation ICON_PLUS = gui("icon_plus");
    private static final ResourceLocation ICON_ARROW_DOWN = gui("icon_arrow_down");
    private static final ResourceLocation ICON_SCROLL_UP = gui("icon_scroll_up");
    private static final ResourceLocation ICON_SCROLL_UP_DISABLED = gui("icon_scroll_up_disabled");
    private static final ResourceLocation ICON_SCROLL_DOWN = gui("icon_scroll_down");
    private static final ResourceLocation ICON_SCROLL_DOWN_DISABLED = gui("icon_scroll_down_disabled");
    private static final ResourceLocation ICON_TOGGLE_LEFT = gui("icon_toggle_left");
    private static final ResourceLocation ICON_TOGGLE_RIGHT = gui("icon_toggle_right");
    private static final ResourceLocation ICON_EXTRA_TRASH = gui("icon_extra_trash");
    private static final ResourceLocation ICON_EXTRA_WEATHER = gui("icon_extra_weather");
    private static final ResourceLocation ICON_EXTRA_GAMEMODE = gui("icon_extra_gamemode");
    private static final ResourceLocation ICON_EXTRA_HEAL = gui("icon_extra_heal");
    private static final ResourceLocation ICON_EXTRA_MORNING = gui("icon_extra_morning");
    private static final ResourceLocation ICON_EXTRA_EVENING = gui("icon_extra_evening");
    private static final ResourceLocation ICON_EXTRA_NIGHT = gui("icon_extra_night");
    private static final ResourceLocation ICON_EXTRA_MIDNIGHT = gui("icon_extra_midnight");
    private static final ResourceLocation[] EXTRA_ICONS = {
            ICON_EXTRA_TRASH,
            ICON_EXTRA_WEATHER,
            ICON_EXTRA_GAMEMODE,
            ICON_EXTRA_HEAL,
            ICON_EXTRA_MORNING,
            ICON_EXTRA_EVENING,
            ICON_EXTRA_NIGHT,
            ICON_EXTRA_MIDNIGHT
    };

    private static final ResourceLocation RECIPE_ARROW =
            new ResourceLocation("atlasitems", "textures/gui/recipe_arrow.png");

    private static final ResourceLocation BACKDROP = gui("backdrop");
    private static final ResourceLocation DIVIDER = gui("divider");
    private static final ResourceLocation DIVIDER_DARK = gui("divider_dark");
    private static final ResourceLocation ROW_HOVER = gui("row_hover");
    private static final ResourceLocation ROW_SELECTED = gui("row_selected");
    private static final ResourceLocation SLIDER_BLOCKED = gui("slider_blocked");

    private static ResourceLocation gui(String name) {
        return new ResourceLocation("atlasitems", "textures/gui/" + name + ".png");
    }

    private Draw() {
    }

    static Palette palette() {
        return STANDARD;
    }

    static void click(Minecraft mc) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }


    private static void blit(GuiGraphics gui, ResourceLocation tex, int x, int y, int w, int h,
            int texW, int texH) {
        blitRegion(gui, tex, x, y, w, h, 0, 0, texW, texH, texW, texH);
    }

    private static void blitRegion(GuiGraphics gui, ResourceLocation tex, int x, int y, int w, int h,
            int u, int v, int uw, int uh, int texW, int texH) {
        if (w <= 0 || h <= 0 || uw <= 0 || uh <= 0) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        try {
            gui.blit(tex, x, y, w, h, (float) u, (float) v, uw, uh, texW, texH);
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void nineSlice(GuiGraphics gui, ResourceLocation tex, int x, int y, int w, int h,
            int m, int texW, int texH) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w < m * 2 || h < m * 2) {
            blitRegion(gui, tex, x, y, w, h, m, m, 1, 1, texW, texH);
            return;
        }
        int right = x + w;
        int bottom = y + h;
        int midW = w - m * 2;
        int midH = h - m * 2;
        blitRegion(gui, tex, x, y, m, m, 0, 0, m, m, texW, texH);
        blitRegion(gui, tex, right - m, y, m, m, texW - m, 0, m, m, texW, texH);
        blitRegion(gui, tex, x, bottom - m, m, m, 0, texH - m, m, m, texW, texH);
        blitRegion(gui, tex, right - m, bottom - m, m, m, texW - m, texH - m, m, m, texW, texH);
        if (midW > 0) {
            blitRegion(gui, tex, x + m, y, midW, m, m, 0, texW - m * 2, m, texW, texH);
            blitRegion(gui, tex, x + m, bottom - m, midW, m, m, texH - m, texW - m * 2, m, texW, texH);
        }
        if (midH > 0) {
            blitRegion(gui, tex, x, y + m, m, midH, 0, m, m, texH - m * 2, texW, texH);
            blitRegion(gui, tex, right - m, y + m, m, midH, texW - m, m, m, texH - m * 2, texW, texH);
        }
        if (midW > 0 && midH > 0) {
            blitRegion(gui, tex, x + m, y + m, midW, midH, m, m, texW - m * 2, texH - m * 2, texW, texH);
        }
    }


    static void highlight(GuiGraphics gui, int x, int y) {
        blit(gui, SLOT_HIGHLIGHT, x + 1, y + 1, 16, 16, 16, 16);
    }

    static void activeHighlight(GuiGraphics gui, int x, int y) {
        blit(gui, SLOT_ACTIVE, x, y, 18, 18, 18, 18);
    }

    static void slot(GuiGraphics gui, int x, int y) {
        blit(gui, SLOT, x, y, 18, 18, 18, 18);
    }


    static void panel(GuiGraphics gui, int x, int y, int w, int h) {
        panel(gui, x, y, w, h, palette().panelFace);
    }

    static void panel(GuiGraphics gui, int x, int y, int w, int h, int face) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w < 6 || h < 6) {
            blitRegion(gui, PANEL, x, y, w, h, 12, 12, 1, 1, 24, 24);
            return;
        }
        nineSlice(gui, PANEL, x, y, w, h, 3, 24, 24);
    }

    static void modalPanel(GuiGraphics gui, int x, int y, int w, int h) {
        panel(gui, x, y, w, h);
    }

    static void panelOpenLeft(GuiGraphics gui, int x, int y, int w, int h, int face,
            int openTop, int openBottom) {
        panel(gui, x, y, w, h, face);
        if (w < 6 || h < 6) {
            return;
        }
        int from = Math.max(openTop, y + 2);
        int to = Math.min(openBottom, y + h - 2);
        if (to > from) {
            blitRegion(gui, PANEL, x, from, 3, to - from, 12, 12, 1, 1, 24, 24);
        }
    }

    static void panelOpenRight(GuiGraphics gui, int x, int y, int w, int h, int face,
            int openTop, int openBottom) {
        panel(gui, x, y, w, h, face);
        if (w < 6 || h < 6) {
            return;
        }
        int from = Math.max(openTop, y + 2);
        int to = Math.min(openBottom, y + h - 2);
        if (to > from) {
            blitRegion(gui, PANEL, x + w - 3, from, 3, to - from, 12, 12, 1, 1, 24, 24);
        }
    }


    static void tab(GuiGraphics gui, int x, int y, int w, int h, int face,
            boolean seamLeft, boolean seamRight, int seamTop, int seamBottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        ResourceLocation narrow;
        ResourceLocation wide;
        if (seamLeft) {
            narrow = TAB_NARROW_ACTIVE_LEFT;
            wide = TAB_WIDE_ACTIVE_LEFT;
        } else if (seamRight) {
            narrow = TAB_NARROW_ACTIVE_RIGHT;
            wide = TAB_WIDE_ACTIVE_RIGHT;
        } else if (face == palette().tabHoverFace) {
            narrow = TAB_NARROW_HOVER;
            wide = TAB_WIDE_HOVER;
        } else {
            narrow = TAB_NARROW_NORMAL;
            wide = TAB_WIDE_NORMAL;
        }
        if (w <= 22) {
            blitRegion(gui, narrow, x, y, w, h, 0, 0, 22, 22, 22, 22);
            return;
        }
        if (w >= 116) {
            blitRegion(gui, wide, x, y, w, h, 0, 0, 116, 22, 116, 22);
            return;
        }
        blitRegion(gui, wide, x, y, 4, h, 0, 0, 4, 22, 116, 22);
        blitRegion(gui, wide, x + 4, y, w - 8, h, 4, 0, 108, 22, 116, 22);
        blitRegion(gui, wide, x + w - 4, y, 4, h, 112, 0, 4, 22, 116, 22);
    }


    static void button(GuiGraphics gui, int x, int y, int w, int h, boolean hovered, boolean enabled) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int v = !enabled ? 46 : hovered ? 86 : 66;
        nineSliceWidgets(gui, WIDGETS, x, y, w, h, 0, v, 200, 20, 3);
    }

    static void optionButton(GuiGraphics gui, int x, int y, int w, int h, boolean selected, boolean hovered) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int v = hovered || selected ? 86 : 66;
        nineSliceWidgets(gui, WIDGETS, x, y, w, h, 0, v, 200, 20, 3);
    }

    private static void nineSliceWidgets(GuiGraphics gui, ResourceLocation tex, int x, int y, int w, int h,
            int u, int v, int srcW, int srcH, int m) {
        if (w < m * 2 || h < m * 2) {
            gui.blit(tex, x, y, w, h, (float) u, (float) v, srcW, srcH, 256, 256);
            return;
        }
        int right = x + w;
        int bottom = y + h;
        gui.blit(tex, x, y, (float) u, (float) v, m, m, 256, 256);
        gui.blit(tex, right - m, y, (float) (u + srcW - m), (float) v, m, m, 256, 256);
        gui.blit(tex, x, bottom - m, (float) u, (float) (v + srcH - m), m, m, 256, 256);
        gui.blit(tex, right - m, bottom - m, (float) (u + srcW - m), (float) (v + srcH - m), m, m, 256, 256);

        gui.blit(tex, x + m, y, w - 2 * m, m, (float) (u + m), (float) v, srcW - 2 * m, m, 256, 256);
        gui.blit(tex, x + m, bottom - m, w - 2 * m, m, (float) (u + m), (float) (v + srcH - m),
                srcW - 2 * m, m, 256, 256);
        gui.blit(tex, x, y + m, m, h - 2 * m, (float) u, (float) (v + m), m, srcH - 2 * m, 256, 256);
        gui.blit(tex, right - m, y + m, m, h - 2 * m, (float) (u + srcW - m), (float) (v + m),
                m, srcH - 2 * m, 256, 256);
        gui.blit(tex, x + m, y + m, w - 2 * m, h - 2 * m, (float) (u + m), (float) (v + m),
                srcW - 2 * m, srcH - 2 * m, 256, 256);
    }


    static void field(GuiGraphics gui, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w >= 2 && h >= 2) {
            nineSlice(gui, FIELD, x, y, w, h, 1, 3, 3);
        } else {
            blitRegion(gui, FIELD, x, y, w, h, 1, 1, 1, 1, 3, 3);
        }
    }

    static void track(GuiGraphics gui, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w >= 2 && h >= 2) {
            nineSlice(gui, TRACK, x, y, w, h, 1, 3, 3);
        } else {
            blitRegion(gui, TRACK, x, y, w, h, 1, 1, 1, 1, 3, 3);
        }
    }

    static void thumb(GuiGraphics gui, int x, int y, int w, int h, boolean dragging) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w < 4 || h < 4) {
            ResourceLocation tex = dragging ? THUMB_NARROW_DRAGGING : THUMB_NARROW_NORMAL;
            if (h == 1) {
                blitRegion(gui, tex, x, y, w, 1, 0, 2, 1, 1, 3, 3);
                return;
            }
            blitRegion(gui, tex, x, y, w, 1, 0, 0, 1, 1, 3, 3);
            if (h > 2) {
                blitRegion(gui, tex, x, y + 1, w, h - 2, 0, 1, 1, 1, 3, 3);
            }
            blitRegion(gui, tex, x, y + h - 1, w, 1, 0, 2, 1, 1, 3, 3);
            return;
        }
        ResourceLocation tex = dragging ? THUMB_WIDE_DRAGGING : THUMB_WIDE_NORMAL;
        int midW = w - 4;
        thumbStrip(gui, tex, x, y, w, midW, 0, 2);
        int mid = h - 4;
        int dy = 0;
        while (dy < mid) {
            int rows = Math.min(2, mid - dy);
            thumbStrip(gui, tex, x, y + 2 + dy, w, midW, 2, rows);
            dy += rows;
        }
        thumbStrip(gui, tex, x, y + h - 2, w, midW, 4, 2);
    }

    private static void thumbStrip(GuiGraphics gui, ResourceLocation tex, int x, int y, int w, int midW,
            int v, int rows) {
        blitRegion(gui, tex, x, y, 2, rows, 0, v, 2, rows, 6, 6);
        if (midW > 0) {
            blitRegion(gui, tex, x + 2, y, midW, rows, 2, v, 1, rows, 6, 6);
        }
        blitRegion(gui, tex, x + w - 2, y, 2, rows, 4, v, 2, rows, 6, 6);
    }


    static void recipeArrow(GuiGraphics gui, int x, int y) {
        gui.blit(RECIPE_ARROW, x, y, 22, 16, 0.0F, 0.0F, 22, 16, 22, 16);
    }


    static void gear(GuiGraphics gui, int x, int y) {
        blit(gui, ICON_GEAR, x, y, 8, 9, 8, 9);
    }

    static void wrench(GuiGraphics gui, int x, int y, boolean active, boolean enabled) {
        if (!enabled) {
            RenderSystem.setShaderColor(0.5F, 0.5F, 0.5F, 0.85F);
        } else if (active) {
            RenderSystem.setShaderColor(1.0F, 0.25F, 0.25F, 1.0F);
        }
        try {
            blit(gui, ICON_WRENCH, x, y, 8, 8, 8, 8);
        } finally {
            if (!enabled) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            } else if (active) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    static void cross(GuiGraphics gui, int x, int y) {
        blit(gui, ICON_CROSS, x, y, 6, 6, 6, 6);
    }

    static void extraIcon(GuiGraphics gui, int index, int x, int y, int size, boolean enabled) {
        if (index < 0 || index >= EXTRA_ICONS.length || size <= 0) {
            return;
        }
        float dim = enabled ? 1.0F : 0.42F;
        float alpha = enabled ? 1.0F : 0.8F;
        RenderSystem.setShaderColor(dim, dim, dim, alpha);
        try {
            blit(gui, EXTRA_ICONS[index], x, y, size, size, 16, 16);
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    static void plusBadge(GuiGraphics gui, int x, int y) {
        blit(gui, ICON_PLUS, x, y, 6, 6, 6, 6);
    }

    static void arrowDown(GuiGraphics gui, int cx, int cy) {
        blit(gui, ICON_ARROW_DOWN, cx - 3, cy - 2, 8, 5, 8, 5);
    }

    static void tabArrow(GuiGraphics gui, int cx, int cy, boolean up, boolean enabled) {
        ResourceLocation tex;
        if (up) {
            tex = enabled ? ICON_SCROLL_UP : ICON_SCROLL_UP_DISABLED;
        } else {
            tex = enabled ? ICON_SCROLL_DOWN : ICON_SCROLL_DOWN_DISABLED;
        }
        blit(gui, tex, cx - 3, cy - 2, 8, 5, 8, 5);
    }

    static void tabsToggleArrow(GuiGraphics gui, int cx, int cy, boolean pointRight) {
        blit(gui, pointRight ? ICON_TOGGLE_RIGHT : ICON_TOGGLE_LEFT, cx - 3, cy - 4, 6, 10, 6, 10);
    }


    static void menu(GuiGraphics gui, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w < 6 || h < 6) {
            blitRegion(gui, MENU, x, y, w, h, 12, 12, 1, 1, 24, 24);
            return;
        }
        nineSlice(gui, MENU, x, y, w, h, 2, 24, 24);
    }

    static void checkbox(GuiGraphics gui, int x, int y, boolean checked, boolean hovered) {
        blit(gui, checked ? CHECKBOX_ON : CHECKBOX_OFF, x, y, 12, 12, 12, 12);
    }


    static void backdrop(GuiGraphics gui, int x, int y, int w, int h) {
        blitRegion(gui, BACKDROP, x, y, w, h, 0, 0, 1, 1, 1, 1);
    }

    static void divider(GuiGraphics gui, int x, int y, int w) {
        blitRegion(gui, DIVIDER, x, y, w, 2, 0, 0, 1, 2, 1, 2);
    }

    static void dividerDark(GuiGraphics gui, int x, int y, int w) {
        blitRegion(gui, DIVIDER_DARK, x, y, w, 1, 0, 0, 1, 1, 1, 1);
    }

    static void rowHover(GuiGraphics gui, int x, int y, int w, int h) {
        blitRegion(gui, ROW_HOVER, x, y, w, h, 0, 0, 1, 1, 1, 1);
    }

    static void rowSelected(GuiGraphics gui, int x, int y, int w, int h) {
        blitRegion(gui, ROW_SELECTED, x, y, w, h, 0, 0, 1, 1, 1, 1);
    }

    static void sliderBlocked(GuiGraphics gui, int x, int y, int w, int h) {
        blitRegion(gui, SLIDER_BLOCKED, x, y, w, h, 0, 0, 1, 1, 1, 1);
    }
}
