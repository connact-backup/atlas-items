package com.atlasitems.catalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.atlasitems.catalog.RecipeIndex.RecipeView;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class RecipeStations {
    public static final class Station {
        public final ItemStack icon;
        public final Component name;
        public final Component modName;
        public final boolean modded;

        Station(ItemStack icon, Component name, Component modName, boolean modded) {
            this.icon = icon;
            this.name = name;
            this.modName = modName;
            this.modded = modded;
        }
    }

    private static final Map<String, String> ALIASES = new HashMap<>();
    private static final Map<RecipeType<?>, Optional<Station>> CACHE = new IdentityHashMap<>();
    private static final Map<String, Component> MOD_NAMES = new HashMap<>();

    static {
        alias("bakery:baking_station", "bakery:baker_station");

        alias("farm_and_charm:pot_cooking", "farm_and_charm:cooking_pot");
        alias("farm_and_charm:crafting_bowl", "farm_and_charm:crafting_bowl");
        alias("farm_and_charm:stove", "farm_and_charm:stove");
        alias("farm_and_charm:mincer", "farm_and_charm:mincer");
        alias("farm_and_charm:roaster", "farm_and_charm:roaster");

        alias("farmersdelight:cooking", "farmersdelight:cooking_pot");
        alias("farmersdelight:cutting", "farmersdelight:cutting_board");

        alias("expandeddelight:juicing", "expandeddelight:juicer");

        alias("create:crushing", "create:crushing_wheel");
        alias("create:cutting", "create:mechanical_saw");
        alias("create:milling", "create:millstone");
        alias("create:mixing", "create:mechanical_mixer");
        alias("create:pressing", "create:mechanical_press");
        alias("create:compacting", "create:mechanical_press");
        alias("create:filling", "create:spout");
        alias("create:emptying", "create:item_drain");
        alias("create:draining", "create:item_drain");
        alias("create:deploying", "create:deployer");
        alias("create:item_application", "create:deployer");
        alias("create:sequenced_assembly", "create:deployer");
        alias("create:haunting", "minecraft:soul_campfire");
        alias("create:splashing", "create:encased_fan");
        alias("create:washing", "create:encased_fan");
        alias("create:smoking", "create:encased_fan");
        alias("create:mechanical_crafting", "create:mechanical_crafter");

        alias("meadow:cooking", "meadow:cooking_cauldron");
        alias("meadow:cheese", "meadow:cheese_form");
        alias("meadow:woodcutting", "meadow:woodcutter");
        alias("sawmill:woodcutting", "sawmill:sawmill");

        alias("brewery:brewing", "brewery:wooden_brewingstation");

        alias("herbalbrews:kettle_brewing", "herbalbrews:tea_kettle");
        alias("herbalbrews:cauldron_brewing", "herbalbrews:cauldron");

        alias("vinery:wine_fermentation", "vinery:fermentation_barrel");
        alias("vinery:apple_mashing", "vinery:apple_press");
        alias("vinery:apple_fermenting", "vinery:fermentation_barrel");

        alias("furnish:furniture_making", "furnish:furniture_workbench");
        alias("alloy_forgery:forging", "alloy_forgery:stone_bricks_forge_controller");

        alias("botanypots:crop", "botanypots:terracotta_botany_pot");
        alias("botanypots:soil", "botanypots:terracotta_botany_pot");
        alias("botanypots:fertilizer", "botanypots:terracotta_botany_pot");
        alias("botanypots:pot_interaction", "botanypots:terracotta_botany_pot");

        alias("lilis_lucky_lures:fish_trap", "lilis_lucky_lures:fish_trap");
        alias("amendments:dye_bottle", "amendments:dye_cauldron");
    }

    private RecipeStations() {
    }

    private static void alias(String typeId, String blockId) {
        ALIASES.put(typeId, blockId);
    }

    public static Station find(RecipeView view) {
        if (view == null || view.type == null) {
            return null;
        }
        return CACHE.computeIfAbsent(view.type, RecipeStations::resolve).orElse(null);
    }

    private static Optional<Station> resolve(RecipeType<?> type) {
        try {
            if (type == RecipeType.CRAFTING) {
                return station("minecraft:crafting_table", false);
            }
            if (type == RecipeType.SMELTING) {
                return station("minecraft:furnace", false);
            }
            if (type == RecipeType.BLASTING) {
                return station("minecraft:blast_furnace", false);
            }
            if (type == RecipeType.SMOKING) {
                return station("minecraft:smoker", false);
            }
            if (type == RecipeType.CAMPFIRE_COOKING) {
                return station("minecraft:campfire", false);
            }
            if (type == RecipeType.STONECUTTING) {
                return station("minecraft:stonecutter", false);
            }
            if (type == RecipeType.SMITHING) {
                return station("minecraft:smithing_table", false);
            }

            ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(type);
            if (typeId == null) {
                return Optional.empty();
            }
            String alias = ALIASES.get(typeId.toString());
            if (alias != null) {
                Optional<Station> byAlias = station(alias, true);
                if (byAlias.isPresent()) {
                    return byAlias;
                }
            }
            if ("minecraft".equals(typeId.getNamespace())) {
                return Optional.empty();
            }
            return station(guessBlock(typeId), true);
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }

    private static Optional<Station> station(String blockId, boolean modded) {
        ResourceLocation id;
        try {
            id = new ResourceLocation(blockId);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == null || block == Blocks.AIR) {
            return Optional.empty();
        }
        Item item = block.asItem();
        if (item == null || item == Items.AIR) {
            return Optional.empty();
        }
        ItemStack icon = new ItemStack(item);
        Component name = block.getName().copy();
        Component modName = modName(id.getNamespace());
        return Optional.of(new Station(icon, name, modName, modded));
    }

    private static String guessBlock(ResourceLocation typeId) {
        String ns = typeId.getNamespace();
        String path = typeId.getPath();
        String pathKey = sortedTokens(path);

        String best = null;
        int bestScore = 0;
        String bestKey = null;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
            if (blockId == null || !ns.equals(blockId.getNamespace())) {
                continue;
            }
            Item item = block.asItem();
            if (item == null || item == Items.AIR) {
                continue;
            }
            String blockPath = blockId.getPath();
            int score = score(path, pathKey, blockPath);
            if (score <= 0) {
                continue;
            }
            String key = blockPath;
            boolean better = score > bestScore
                    || (score == bestScore && best != null
                            && (blockPath.length() < best.length()
                                    || (blockPath.length() == best.length() && key.compareTo(bestKey) < 0)));
            if (better) {
                bestScore = score;
                best = blockPath;
                bestKey = key;
            }
        }
        if (best == null || bestScore < 40) {
            return null;
        }
        return ns + ":" + best;
    }

    private static int score(String typePath, String typeKey, String blockPath) {
        if (blockPath.equals(typePath)) {
            return 1000;
        }
        String blockKey = sortedTokens(blockPath);
        if (!blockKey.isEmpty() && blockKey.equals(typeKey)) {
            return 900;
        }
        int score = 0;
        if (blockPath.length() > typePath.length() && blockPath.startsWith(typePath)
                && (blockPath.charAt(typePath.length()) == '_'
                        || Character.isDigit(blockPath.charAt(typePath.length())))) {
            score = Math.max(score, 300 - (blockPath.length() - typePath.length()));
        } else if (typePath.length() > blockPath.length() && blockPath.length() >= 4
                && typePath.startsWith(blockPath)
                && (typePath.charAt(blockPath.length()) == '_'
                        || Character.isDigit(typePath.charAt(blockPath.length())))) {
            score = Math.max(score, 260 - (typePath.length() - blockPath.length()));
        }

        List<String> typeTokens = tokens(typePath);
        List<String> blockTokens = tokens(blockPath);
        for (String tt : typeTokens) {
            if (tt.length() < 3) {
                continue;
            }
            for (String bt : blockTokens) {
                if (bt.length() < 3) {
                    continue;
                }
                if (tt.equals(bt)) {
                    score += 60 + tt.length();
                } else if (tt.length() >= 4 && bt.length() >= 4) {
                    int prefix = commonPrefix(tt, bt);
                    if (prefix >= 4) {
                        score += 12 * prefix;
                    }
                }
            }
        }
        return score;
    }

    private static int commonPrefix(String a, String b) {
        int max = Math.min(a.length(), b.length());
        int i = 0;
        while (i < max && a.charAt(i) == b.charAt(i)) {
            i++;
        }
        return i;
    }

    private static List<String> tokens(String value) {
        List<String> out = new ArrayList<>();
        for (String part : value.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!part.isEmpty()) {
                out.add(part);
            }
        }
        return out;
    }

    private static String sortedTokens(String value) {
        List<String> list = tokens(value);
        list.sort(Comparator.naturalOrder());
        return String.join("_", list);
    }

    public static String humanize(String path) {
        StringBuilder sb = new StringBuilder();
        for (String part : path.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public static Component modName(String namespace) {
        if ("minecraft".equals(namespace)) {
            return Component.literal("Minecraft");
        }
        return MOD_NAMES.computeIfAbsent(namespace, ns -> {
            try {
                Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer(ns);
                if (mod.isPresent()) {
                    String name = mod.get().getMetadata().getName();
                    if (name != null && !name.isBlank()) {
                        return Component.literal(name);
                    }
                }
            } catch (Throwable ignored) {
            }
            return Component.literal(ns);
        });
    }
}
