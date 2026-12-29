package com.atlasitems.catalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.atlasitems.ModSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemCatalog {
    public static final class Entry {
        public final Item item;
        public final ItemStack stack;
        public final Tab tab;
        public final String id;
        public final String namespace;
        final List<String> hiddenKeys;
        final String nameLower;
        final String modLower;

        Entry(ItemStack stack, Tab tab, List<String> hiddenKeys) {
            this.stack = stack.copy();
            this.item = this.stack.getItem();
            this.tab = tab;
            this.hiddenKeys = hiddenKeys == null || hiddenKeys.isEmpty()
                    ? List.of()
                    : List.copyOf(hiddenKeys);
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(this.item);
            this.id = key != null ? key.toString() : this.item.toString();
            this.namespace = key != null ? key.getNamespace() : "";
            this.nameLower = this.stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            String owners = String.join(" ", this.hiddenKeys);
            this.modLower = (tab.key + " " + tab.name.getString()
                    + " " + tab.searchNamespaces + " " + owners + " " + this.namespace)
                    .toLowerCase(Locale.ROOT);
        }

        boolean matchesTag(String needle) {
            return stack.getTags().anyMatch(tag -> tag.location().toString().toLowerCase(Locale.ROOT).contains(needle));
        }
    }

    public static final class Tab {
        public final String key;
        public final Component name;
        public final ItemStack icon;
        public final boolean isAll;
        final List<Entry> entries = new ArrayList<>();
        final List<String> namespaces = new ArrayList<>();
        String searchNamespaces = "";

        Tab(String key, Component name, ItemStack icon, boolean isAll) {
            this.key = key;
            this.name = name;
            this.icon = icon;
            this.isAll = isAll;
        }

        public String plainName() {
            return name.getString();
        }

        public List<Entry> entries() {
            return entries;
        }

        public int size() {
            return entries.size();
        }
    }

    public static final class Catalog {
        public final List<Tab> tabs;
        public final Tab allTab;
        public final Tab minecraftAllTab;
        public final Tab minecraftTab;
        public final List<Tab> minecraftCreativeTabs;

        Catalog(List<Tab> tabs, Tab allTab, Tab minecraftAllTab, Tab minecraftTab,
                List<Tab> minecraftCreativeTabs) {
            this.tabs = tabs;
            this.allTab = allTab;
            this.minecraftAllTab = minecraftAllTab;
            this.minecraftTab = minecraftTab;
            this.minecraftCreativeTabs = minecraftCreativeTabs;
        }

        public boolean isMinecraftCreativeTab(Tab tab) {
            return tab != null && minecraftCreativeTabs.contains(tab);
        }

        public boolean hasModTabs() {
            for (Tab tab : tabs) {
                if (!tab.isAll && tab != minecraftTab) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final List<ResourceKey<CreativeModeTab>> MINECRAFT_CREATIVE_TAB_ORDER = List.of(
            CreativeModeTabs.BUILDING_BLOCKS,
            CreativeModeTabs.COLORED_BLOCKS,
            CreativeModeTabs.NATURAL_BLOCKS,
            CreativeModeTabs.FUNCTIONAL_BLOCKS,
            CreativeModeTabs.REDSTONE_BLOCKS,
            CreativeModeTabs.TOOLS_AND_UTILITIES,
            CreativeModeTabs.COMBAT,
            CreativeModeTabs.FOOD_AND_DRINKS,
            CreativeModeTabs.INGREDIENTS,
            CreativeModeTabs.SPAWN_EGGS);

    private static final Set<String> VANILLA_CREATIVE_TAB_KEYS = Set.of(
            "minecraft:building_blocks",
            "minecraft:colored_blocks",
            "minecraft:natural_blocks",
            "minecraft:functional_blocks",
            "minecraft:redstone_blocks",
            "minecraft:hotbar",
            "minecraft:search",
            "minecraft:tools_and_utilities",
            "minecraft:combat",
            "minecraft:food_and_drinks",
            "minecraft:ingredients",
            "minecraft:spawn_eggs",
            "minecraft:op_blocks",
            "minecraft:inventory");

    private static final String ALL_TAB_KEY = "all";
    private static final String MINECRAFT_TAB_KEY = "minecraft";

    private static volatile Catalog cached;

    private ItemCatalog() {
    }

    public static Catalog get() {
        Catalog c = cached;
        if (c == null) {
            synchronized (ItemCatalog.class) {
                c = cached;
                if (c == null) {
                    c = build();
                    cached = c;
                }
            }
        }
        return c;
    }

    private static Catalog build() {
        rebuildCreativeTabs();

        List<CreativeModeTab> creativeTabs = new ArrayList<>();
        Map<CreativeModeTab, List<ItemStack>> tabDisplays = new IdentityHashMap<>();
        try {
            for (CreativeModeTab creativeTab : BuiltInRegistries.CREATIVE_MODE_TAB) {
                if (creativeTab == null) {
                    continue;
                }
                creativeTabs.add(creativeTab);
                tabDisplays.put(creativeTab, displayItems(creativeTab));
            }
        } catch (Throwable ignored) {
        }

        Map<Item, Integer> globalOrder = new IdentityHashMap<>();
        int globalPos = 0;
        for (CreativeModeTab creativeTab : creativeTabs) {
            if (isStorageTab(creativeTab)) {
                continue;
            }
            for (ItemStack stack : tabDisplays.getOrDefault(creativeTab, List.of())) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                Item item = stack.getItem();
                if (item == Items.AIR) {
                    continue;
                }
                if (!globalOrder.containsKey(item)) {
                    globalOrder.put(item, globalPos++);
                }
            }
        }

        Map<Item, List<String>> itemTabKeys = new IdentityHashMap<>();
        List<Tab> modTabs = new ArrayList<>();
        for (CreativeModeTab creativeTab : creativeTabs) {
            ResourceLocation tabId = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(creativeTab);
            if (tabId == null || isVanillaCreativeTab(tabId) || isStorageTab(creativeTab)) {
                continue;
            }
            List<ItemStack> display = tabDisplays.getOrDefault(creativeTab, List.of());
            if (!isVisibleCreativeTab(creativeTab, display)) {
                continue;
            }

            String key = tabId.toString();
            Component name = creativeDisplayName(creativeTab, tabId);
            ItemStack icon = creativeIcon(creativeTab, display);

            Map<Item, Boolean> seen = new IdentityHashMap<>();
            List<ItemStack> uniqueStacks = new ArrayList<>();
            Set<String> namespaces = new LinkedHashSet<>();
            namespaces.add(tabId.getNamespace());
            for (ItemStack stack : display) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                Item item = stack.getItem();
                if (item == Items.AIR || seen.put(item, Boolean.TRUE) != null) {
                    continue;
                }
                uniqueStacks.add(stack);
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
                if (itemKey != null) {
                    namespaces.add(itemKey.getNamespace());
                }
            }

            Tab tab = new Tab(key, name, icon, false);
            tab.namespaces.addAll(namespaces);
            tab.searchNamespaces = String.join(" ", namespaces);
            for (ItemStack stack : uniqueStacks) {
                tab.entries.add(new Entry(stack, tab, List.of(key)));
                Item item = stack.getItem();
                List<String> owners = itemTabKeys.get(item);
                if (owners == null) {
                    owners = new ArrayList<>(2);
                    itemTabKeys.put(item, owners);
                }
                if (!owners.contains(key)) {
                    owners.add(key);
                }
            }
            modTabs.add(tab);
        }

        List<Tab> minecraftCreativeTabs = buildMinecraftCreativeTabs(tabDisplays, itemTabKeys);

        ItemStack minecraftIcon = !minecraftCreativeTabs.isEmpty()
                ? minecraftCreativeTabs.get(0).icon.copy()
                : new ItemStack(Items.BRICKS);
        Tab minecraftTab = new Tab(MINECRAFT_TAB_KEY,
                Component.translatable("atlasitems.tab.minecraft"), minecraftIcon, false);
        minecraftTab.namespaces.add("minecraft");
        minecraftTab.searchNamespaces = "minecraft";

        Tab all = new Tab(ALL_TAB_KEY, Component.translatable("atlasitems.tab.all"),
                new ItemStack(Items.COMPASS), true);
        Tab minecraftAll = new Tab(ALL_TAB_KEY, Component.translatable("atlasitems.tab.all"),
                new ItemStack(Items.COMPASS), true);

        Comparator<Entry> ordering = (a, b) -> {
            Integer ga = globalOrder.get(a.item);
            Integer gb = globalOrder.get(b.item);
            if (ga != null || gb != null) {
                if (ga == null) {
                    return 1;
                }
                if (gb == null) {
                    return -1;
                }
                int c = Integer.compare(ga, gb);
                if (c != 0) {
                    return c;
                }
            }
            return a.id.compareTo(b.id);
        };

        Map<Item, Boolean> modAllSeen = new IdentityHashMap<>();
        List<Entry> modAllEntries = new ArrayList<>();
        for (Tab tab : modTabs) {
            for (Entry source : tab.entries) {
                if (modAllSeen.put(source.item, Boolean.TRUE) != null) {
                    continue;
                }
                List<String> owners = itemTabKeys.get(source.item);
                List<String> hiddenKeys = owners == null || owners.isEmpty()
                        ? List.of(tab.key)
                        : List.copyOf(owners);
                modAllEntries.add(new Entry(source.stack.copy(), tab, hiddenKeys));
            }
        }
        modAllEntries.sort(ordering);
        all.entries.addAll(modAllEntries);

        Map<Item, Boolean> mcAllSeen = new IdentityHashMap<>();
        for (Tab creativeTab : minecraftCreativeTabs) {
            for (Entry source : creativeTab.entries) {
                if (mcAllSeen.put(source.item, Boolean.TRUE) != null) {
                    continue;
                }
                minecraftAll.entries.add(new Entry(source.stack.copy(), minecraftTab,
                        source.hiddenKeys));
            }
        }

        List<Entry> minecraftEntries = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == null || item == Items.AIR) {
                continue;
            }
            ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
            if (itemKey == null || !"minecraft".equals(itemKey.getNamespace())) {
                continue;
            }
            minecraftEntries.add(new Entry(new ItemStack(item), minecraftTab,
                    List.of(MINECRAFT_TAB_KEY)));
        }
        minecraftEntries.sort(ordering);
        minecraftTab.entries.addAll(minecraftEntries);

        List<Tab> tabs = new ArrayList<>(modTabs.size() + 2);
        tabs.add(all);
        tabs.add(minecraftTab);
        tabs.addAll(modTabs);
        return new Catalog(List.copyOf(tabs), all, minecraftAll, minecraftTab, minecraftCreativeTabs);
    }

    private static List<Tab> buildMinecraftCreativeTabs(Map<CreativeModeTab, List<ItemStack>> tabDisplays,
            Map<Item, List<String>> itemTabKeys) {
        List<Tab> result = new ArrayList<>();
        for (ResourceKey<CreativeModeTab> key : MINECRAFT_CREATIVE_TAB_ORDER) {
            CreativeModeTab creativeTab;
            try {
                creativeTab = BuiltInRegistries.CREATIVE_MODE_TAB.get(key);
            } catch (Throwable ignored) {
                continue;
            }
            if (creativeTab == null) {
                continue;
            }
            List<ItemStack> display = tabDisplays.getOrDefault(creativeTab, List.of());
            ItemStack icon = creativeIcon(creativeTab, display);
            ResourceLocation keyId = key.location();
            String path = keyId != null ? keyId.getPath() : "creative_tab";

            Map<Item, Boolean> seen = new IdentityHashMap<>();
            List<ItemStack> uniqueStacks = new ArrayList<>();
            Set<String> namespaces = new LinkedHashSet<>();
            namespaces.add("minecraft");
            for (ItemStack stack : display) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                Item item = stack.getItem();
                if (item == Items.AIR || seen.put(item, Boolean.TRUE) != null) {
                    continue;
                }
                uniqueStacks.add(stack);
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
                if (itemKey != null) {
                    namespaces.add(itemKey.getNamespace());
                }
            }

            Component name;
            try {
                name = creativeTab.getDisplayName();
            } catch (Throwable ignored) {
                name = null;
            }
            if (name == null) {
                name = Component.literal(path);
            }
            Tab tab = new Tab("creative/" + path, name, icon, false);
            tab.namespaces.addAll(namespaces);
            tab.searchNamespaces = String.join(" ", namespaces);
            for (ItemStack stack : uniqueStacks) {
                tab.entries.add(new Entry(stack, tab, hiddenKeysForAll(stack.getItem(), itemTabKeys)));
            }
            result.add(tab);
        }
        return List.copyOf(result);
    }

    private static List<String> hiddenKeysForAll(Item item, Map<Item, List<String>> itemTabKeys) {
        List<String> modKeys = itemTabKeys.get(item);
        ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
        boolean vanillaNamespace = itemKey != null && "minecraft".equals(itemKey.getNamespace());
        if (!vanillaNamespace) {
            return modKeys == null || modKeys.isEmpty() ? List.of() : List.copyOf(modKeys);
        }
        if (modKeys == null || modKeys.isEmpty()) {
            return List.of(MINECRAFT_TAB_KEY);
        }
        List<String> out = new ArrayList<>(modKeys.size() + 1);
        out.add(MINECRAFT_TAB_KEY);
        out.addAll(modKeys);
        return List.copyOf(out);
    }

    private static void rebuildCreativeTabs() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.level == null) {
                return;
            }
            boolean hasPermissions = mc.player != null && mc.player.hasPermissions(2);
            CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), hasPermissions, mc.level.registryAccess());
        } catch (Throwable ignored) {
        }
    }

    private static List<ItemStack> displayItems(CreativeModeTab tab) {
        try {
            List<ItemStack> out = new ArrayList<>();
            for (ItemStack stack : tab.getDisplayItems()) {
                if (stack != null && !stack.isEmpty()) {
                    out.add(stack);
                }
            }
            return out;
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    private static Component creativeDisplayName(CreativeModeTab tab, ResourceLocation tabId) {
        try {
            Component name = tab.getDisplayName();
            if (name != null) {
                return name;
            }
        } catch (Throwable ignored) {
        }
        return Component.literal(tabId.toString());
    }

    private static ItemStack creativeIcon(CreativeModeTab tab, List<ItemStack> display) {
        try {
            ItemStack icon = tab.getIconItem();
            if (icon != null && !icon.isEmpty()) {
                return icon.copy();
            }
        } catch (Throwable ignored) {
        }
        for (ItemStack stack : display) {
            if (stack != null && !stack.isEmpty()) {
                return stack.copy();
            }
        }
        return new ItemStack(Items.BARRIER);
    }

    private static boolean isVisibleCreativeTab(CreativeModeTab tab, List<ItemStack> display) {
        try {
            return tab.shouldDisplay();
        } catch (Throwable ignored) {
            try {
                return tab.getType() != CreativeModeTab.Type.CATEGORY || !display.isEmpty();
            } catch (Throwable ignoredAgain) {
                return !display.isEmpty();
            }
        }
    }

    private static boolean isVanillaCreativeTab(ResourceLocation tabId) {
        return tabId != null && VANILLA_CREATIVE_TAB_KEYS.contains(tabId.toString());
    }

    private static boolean isStorageTab(CreativeModeTab tab) {
        try {
            CreativeModeTab.Type type = tab.getType();
            return type == CreativeModeTab.Type.SEARCH || type == CreativeModeTab.Type.INVENTORY;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isEntryHidden(Entry entry, ModSettings settings) {
        if (entry.hiddenKeys.isEmpty()) {
            return false;
        }
        for (String key : entry.hiddenKeys) {
            if (!settings.isTabHidden(key)) {
                return false;
            }
        }
        return true;
    }

    public static List<Entry> filter(Tab tab, String query) {
        ModSettings settings = ModSettings.get();
        boolean hasQuery = query != null && !query.isBlank();
        String[] tokens = hasQuery ? query.trim().toLowerCase(Locale.ROOT).split("\\s+") : new String[0];
        List<Entry> out = new ArrayList<>();
        outer:
        for (Entry e : tab.entries) {
            if (isEntryHidden(e, settings)) {
                continue;
            }
            for (String token : tokens) {
                if (token.startsWith("@")) {
                    String needle = token.substring(1);
                    if (!needle.isEmpty() && !e.modLower.contains(needle)) {
                        continue outer;
                    }
                } else if (token.startsWith("#")) {
                    String needle = token.substring(1);
                    if (!needle.isEmpty() && !e.matchesTag(needle)) {
                        continue outer;
                    }
                } else if (!e.nameLower.contains(token) && !e.id.contains(token) && !e.modLower.contains(token)) {
                    continue outer;
                }
            }
            out.add(e);
        }
        return out;
    }
}
