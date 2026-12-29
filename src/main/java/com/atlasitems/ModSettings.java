package com.atlasitems;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.GameType;

public final class ModSettings {
    public static final int MIN_GRID_COLUMNS = 3;
    public static final int MAX_GRID_COLUMNS = 6;
    public static final int DEFAULT_GRID_COLUMNS = MAX_GRID_COLUMNS;

    public enum PanelMode {
        ALWAYS,
        CREATIVE_ONLY,
        SURVIVAL_ONLY;

        public static PanelMode fromName(String name) {
            if (name != null) {
                for (PanelMode mode : values()) {
                    if (mode.name().equalsIgnoreCase(name.trim())) {
                        return mode;
                    }
                }
            }
            return ALWAYS;
        }

        public boolean allows(GameType gameType) {
            return switch (this) {
                case ALWAYS -> true;
                case CREATIVE_ONLY -> gameType == GameType.CREATIVE;
                case SURVIVAL_ONLY -> gameType == GameType.SURVIVAL;
            };
        }
    }

    public enum Theme {
        STANDARD,
        TRANSPARENT;

        public static Theme fromName(String name) {
            if (name != null) {
                for (Theme theme : values()) {
                    if (theme.name().equalsIgnoreCase(name.trim())) {
                        return theme;
                    }
                }
            }
            return STANDARD;
        }
    }

    private static ModSettings instance;

    private boolean panelLeft;
    private PanelMode panelMode = PanelMode.ALWAYS;
    private Theme theme = Theme.STANDARD;
    private Boolean panelToggleOverride;
    private boolean extraFeatures = true;
    private boolean hotbarPresets = true;
    private int gridColumns = DEFAULT_GRID_COLUMNS;
    private final Set<String> hiddenTabs = new TreeSet<>();
    private int tabRevision;
    private boolean loaded;

    private ModSettings() {
    }

    public static synchronized ModSettings get() {
        if (instance == null) {
            instance = new ModSettings();
            instance.load();
        }
        return instance;
    }

    public boolean isPanelLeft() {
        return panelLeft;
    }

    public void setPanelLeft(boolean value) {
        if (panelLeft != value) {
            panelLeft = value;
            save();
        }
    }

    public PanelMode getPanelMode() {
        return panelMode;
    }

    public void setPanelMode(PanelMode mode) {
        PanelMode next = mode == null ? PanelMode.ALWAYS : mode;
        boolean changed = panelMode != next;
        panelMode = next;
        panelToggleOverride = null;
        if (changed) {
            save();
        }
    }

    public boolean isPanelVisible(GameType gameType) {
        if (panelToggleOverride != null) {
            return panelToggleOverride;
        }
        return panelMode.allows(gameType);
    }

    public void togglePanel(GameType gameType) {
        panelToggleOverride = !isPanelVisible(gameType);
    }

    public Theme getTheme() {
        return theme;
    }

    public void setTheme(Theme value) {
        Theme next = value == null ? Theme.STANDARD : value;
        if (theme != next) {
            theme = next;
            save();
        }
    }

    public boolean isExtraFeaturesEnabled() {
        return extraFeatures;
    }

    public void setExtraFeaturesEnabled(boolean value) {
        if (extraFeatures != value) {
            extraFeatures = value;
            save();
        }
    }

    public boolean isHotbarPresetsEnabled() {
        return hotbarPresets;
    }

    public void setHotbarPresetsEnabled(boolean value) {
        if (hotbarPresets != value) {
            hotbarPresets = value;
            save();
        }
    }

    public int getGridColumns() {
        return gridColumns;
    }

    public void setGridColumns(int value) {
        int clamped = Math.max(MIN_GRID_COLUMNS, Math.min(MAX_GRID_COLUMNS, value));
        if (gridColumns != clamped) {
            gridColumns = clamped;
            save();
        }
    }

    public boolean isTabHidden(String tabKey) {
        return tabKey != null && hiddenTabs.contains(tabKey);
    }

    public int hiddenCount() {
        return hiddenTabs.size();
    }

    public int getTabRevision() {
        return tabRevision;
    }

    public void setTabHidden(String tabKey, boolean hidden) {
        if (tabKey == null) {
            return;
        }
        boolean changed = hidden ? hiddenTabs.add(tabKey) : hiddenTabs.remove(tabKey);
        if (changed) {
            tabRevision++;
            save();
        }
    }

    private Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("atlasitems.properties");
    }

    private void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        } catch (IOException | RuntimeException ignored) {
            return;
        }
        panelLeft = Boolean.parseBoolean(props.getProperty("panelLeft", "false"));
        panelMode = PanelMode.fromName(props.getProperty("panelMode", PanelMode.ALWAYS.name()));
        theme = Theme.fromName(props.getProperty("theme", Theme.STANDARD.name()));
        extraFeatures = Boolean.parseBoolean(props.getProperty("extraFeatures", "true"));
        hotbarPresets = Boolean.parseBoolean(props.getProperty("hotbarPresets", "true"));
        try {
            int stored = Integer.parseInt(props.getProperty("gridColumns",
                    Integer.toString(DEFAULT_GRID_COLUMNS)));
            gridColumns = stored <= 0 ? DEFAULT_GRID_COLUMNS
                    : Math.max(MIN_GRID_COLUMNS, Math.min(MAX_GRID_COLUMNS, stored));
        } catch (NumberFormatException ignored) {
            gridColumns = DEFAULT_GRID_COLUMNS;
        }
        hiddenTabs.clear();
        String hidden = props.getProperty("hiddenTabs", "");
        if (!hidden.isBlank()) {
            for (String key : hidden.split(",")) {
                String trimmed = key.trim();
                if (!trimmed.isEmpty()) {
                    hiddenTabs.add(trimmed);
                }
            }
        }
    }

    private void save() {
        Properties props = new Properties();
        props.setProperty("panelLeft", Boolean.toString(panelLeft));
        props.setProperty("panelMode", panelMode.name());
        props.setProperty("theme", theme.name());
        props.setProperty("extraFeatures", Boolean.toString(extraFeatures));
        props.setProperty("hotbarPresets", Boolean.toString(hotbarPresets));
        props.setProperty("gridColumns", Integer.toString(gridColumns));
        props.setProperty("hiddenTabs", String.join(",", hiddenTabs));
        Path path = configPath();
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "Atlas Items client settings");
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
