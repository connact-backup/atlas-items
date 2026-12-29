package com.atlasitems.catalog;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.atlasitems.mixin.SmithingTransformRecipeAccessor;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;

public final class RecipeIndex {
    public enum Layout {
        SHAPED,
        GRID,
        COMPACT,
        SINGLE,
        SMITHING,
        NONE
    }

    public static final class IngredientView {
        public static final IngredientView EMPTY = new IngredientView(List.of(), "");

        public final List<ItemStack> items;
        public final String signature;

        IngredientView(List<ItemStack> items, String signature) {
            this.items = items;
            this.signature = signature;
        }

        public boolean isEmpty() {
            return items.isEmpty();
        }
    }

    public static final class RecipeView {
        public final ResourceLocation id;
        public final RecipeType<?> type;
        public final ItemStack result;
        public final Layout layout;
        public final int gridWidth;
        public final int gridHeight;
        public final List<IngredientView> cells;
        public final int cookingTime;
        public final int rank;

        RecipeView(ResourceLocation id, RecipeType<?> type, ItemStack result, Layout layout, int gridWidth,
                int gridHeight, List<IngredientView> cells, int cookingTime, int rank) {
            this.id = id;
            this.type = type;
            this.result = result;
            this.layout = layout;
            this.gridWidth = gridWidth;
            this.gridHeight = gridHeight;
            this.cells = cells;
            this.cookingTime = cookingTime;
            this.rank = rank;
        }
    }

    public static final class Index {
        public static final Index EMPTY = new Index(Map.of(), null);

        private static final class RawRecipe {
            final Recipe<?> recipe;
            final ItemStack result;

            RawRecipe(Recipe<?> recipe, ItemStack result) {
                this.recipe = recipe;
                this.result = result;
            }
        }

        private final Map<Item, List<RawRecipe>> byOutput;
        private final Map<Item, List<RecipeView>> resolved = new HashMap<>();
        private final RegistryAccess access;

        Index(Map<Item, List<RawRecipe>> byOutput, RegistryAccess access) {
            this.byOutput = byOutput;
            this.access = access;
        }

        public List<RecipeView> recipesFor(Item item) {
            if (item == null) {
                return List.of();
            }
            List<RecipeView> done = resolved.get(item);
            if (done != null) {
                return done;
            }
            List<RawRecipe> raw = byOutput.get(item);
            if (raw == null) {
                return List.of();
            }
            List<RecipeView> views = new ArrayList<>(raw.size());
            for (RawRecipe entry : raw) {
                try {
                    RecipeView view = buildView(entry.recipe, entry.result, access);
                    if (view != null) {
                        views.add(view);
                    }
                } catch (RuntimeException ignored) {
                }
            }
            sortAndDedupe(views);
            List<RecipeView> frozen = List.copyOf(views);
            resolved.put(item, frozen);
            return frozen;
        }
    }

    private static ClientLevel cachedLevel;
    private static RecipeManager cachedManager;
    private static int cachedSize = -1;
    private static Index cachedIndex = Index.EMPTY;
    private static final Map<Class<?>, List<Method>> INGREDIENT_GETTERS = new HashMap<>();
    private static final Map<Class<?>, List<Field>> INGREDIENT_FIELDS = new HashMap<>();

    private RecipeIndex() {
    }

    public static Index get(ClientLevel level) {
        if (level == null) {
            return Index.EMPTY;
        }
        RecipeManager manager = level.getRecipeManager();
        Collection<Recipe<?>> recipes = manager.getRecipes();
        if (level != cachedLevel || manager != cachedManager || recipes.size() != cachedSize) {
            cachedIndex = build(level, recipes);
            cachedLevel = level;
            cachedManager = manager;
            cachedSize = recipes.size();
        }
        return cachedIndex;
    }

    private static Index build(ClientLevel level, Collection<Recipe<?>> recipes) {
        RegistryAccess access = level.registryAccess();
        Map<Item, List<Index.RawRecipe>> map = new HashMap<>();
        for (Recipe<?> recipe : recipes) {
            try {
                ItemStack result = recipe.getResultItem(access);
                if (result == null || result.isEmpty()) {
                    continue;
                }
                map.computeIfAbsent(result.getItem(), k -> new ArrayList<>())
                        .add(new Index.RawRecipe(recipe, result.copy()));
            } catch (RuntimeException ignored) {
            }
        }
        return new Index(map, access);
    }

    private static void sortAndDedupe(List<RecipeView> views) {
        Comparator<RecipeView> order = Comparator.comparingInt((RecipeView v) -> v.rank)
                .thenComparingInt(v -> isModded(v) ? 1 : 0)
                .thenComparing(v -> v.id.toString());
        views.sort(order);
        List<RecipeView> unique = new ArrayList<>(views.size());
        Set<String> seenExact = new HashSet<>();
        Map<String, Integer> groupIndex = new HashMap<>();
        for (RecipeView view : views) {
            String exactKey = recipePageKey(view);
            if (!seenExact.add(exactKey)) {
                continue;
            }
            if (isCookingType(view.type)) {
                unique.add(view);
                continue;
            }
            String groupKey = duplicateGroupKey(view);
            if (groupKey == null) {
                unique.add(view);
                continue;
            }
            Integer existingIndex = groupIndex.get(groupKey);
            if (existingIndex == null) {
                groupIndex.put(groupKey, unique.size());
                unique.add(view);
                continue;
            }
            RecipeView existing = unique.get(existingIndex);
            if (!isModded(view) && isModded(existing)) {
                seenExact.remove(recipePageKey(existing));
                unique.set(existingIndex, view);
            } else if (!isModded(view) && !isModded(existing)) {
                unique.add(view);
            }
        }
        views.clear();
        views.addAll(unique);
    }

    private static boolean isCookingType(RecipeType<?> type) {
        return type == RecipeType.SMELTING || type == RecipeType.BLASTING
                || type == RecipeType.SMOKING || type == RecipeType.CAMPFIRE_COOKING;
    }

    private static boolean isModded(RecipeView view) {
        if (view.id != null && !"minecraft".equals(view.id.getNamespace())) {
            return true;
        }
        ResourceLocation typeId = view.type != null ? BuiltInRegistries.RECIPE_TYPE.getKey(view.type) : null;
        return typeId == null || !"minecraft".equals(typeId.getNamespace());
    }

    private static String duplicateGroupKey(RecipeView view) {
        String ingredients = ingredientSetKey(view.cells);
        if (ingredients == null) {
            return null;
        }
        return stackIdentity(view.result) + '|' + ingredients;
    }

    private static String ingredientSetKey(List<IngredientView> cells) {
        if (cells == null || cells.isEmpty()) {
            return null;
        }
        Set<String> groups = new java.util.TreeSet<>();
        for (IngredientView cell : cells) {
            if (cell == null || cell.isEmpty()) {
                continue;
            }
            Set<String> items = new java.util.TreeSet<>();
            for (ItemStack stack : cell.items) {
                if (stack != null && !stack.isEmpty()) {
                    items.add(stackIdentity(stack));
                }
            }
            if (!items.isEmpty()) {
                groups.add(String.join(",", items));
            }
        }
        if (groups.isEmpty()) {
            return null;
        }
        return String.join(";", groups);
    }

    private static String stackIdentity(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        StringBuilder sb = new StringBuilder();
        sb.append(id != null ? id : stack.getItem().toString());
        if (stack.getTag() != null) {
            sb.append('#').append(stack.getTag());
        }
        return sb.toString();
    }

    private static String recipePageKey(RecipeView view) {
        StringBuilder sb = new StringBuilder(192);
        ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(view.type);
        sb.append(typeId != null ? typeId : view.type.getClass().getName()).append('|');
        sb.append(view.cookingTime).append('|');
        appendStackKey(sb, view.result);
        sb.append('|');
        if (view.layout == Layout.SHAPED || view.layout == Layout.GRID) {
            String[] grid = new String[9];
            Arrays.fill(grid, "");
            if (view.layout == Layout.SHAPED) {
                int gw = Math.max(1, Math.min(3, view.gridWidth));
                int gh = Math.max(1, Math.min(3, view.gridHeight));
                int count = Math.min(view.cells.size(), gw * gh);
                for (int i = 0; i < count; i++) {
                    grid[craftingGridIndex(i, gw, gh)] = ingredientKey(view.cells.get(i));
                }
            } else {
                int count = view.cells.size();
                int dim = shapelessGridSize(count);
                int bounded = Math.min(count, dim * dim);
                for (int i = 0; i < bounded; i++) {
                    grid[craftingGridIndex(i, dim, dim)] = ingredientKey(view.cells.get(i));
                }
            }
            sb.append("grid:");
            for (String cell : grid) {
                sb.append(cell).append('\u001f');
            }
        } else if (view.layout == Layout.SINGLE) {
            sb.append("single:");
            if (!view.cells.isEmpty()) {
                sb.append(ingredientKey(view.cells.get(0)));
            }
        } else {
            sb.append(view.layout).append(':');
            for (IngredientView cell : view.cells) {
                sb.append(ingredientKey(cell)).append('\u001f');
            }
        }
        return sb.toString();
    }

    private static String ingredientKey(IngredientView view) {
        if (view == null || view.isEmpty()) {
            return "";
        }
        List<String> keys = new ArrayList<>(view.items.size());
        for (ItemStack stack : view.items) {
            StringBuilder key = new StringBuilder();
            appendStackKey(key, stack);
            keys.add(key.toString());
        }
        Collections.sort(keys);
        return String.join(",", keys);
    }

    private static void appendStackKey(StringBuilder sb, ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        sb.append(id != null ? id : stack.getItem().toString());
        sb.append('*').append(stack.getCount());
        if (stack.getTag() != null) {
            sb.append('#').append(stack.getTag());
        }
    }

    private static int shapelessGridSize(int ingredientCount) {
        if (ingredientCount > 4) {
            return 3;
        }
        if (ingredientCount > 1) {
            return 2;
        }
        return 1;
    }

    private static int craftingGridIndex(int index, int width, int height) {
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

    private static RecipeView buildView(Recipe<?> recipe, ItemStack result, RegistryAccess access) {
        if (result == null || result.isEmpty()) {
            return null;
        }
        Layout layout;
        int gw = 0;
        int gh = 0;
        List<IngredientView> cells;
        int cookingTime = 0;
        int rank;

        if (recipe instanceof ShapedRecipe shaped && !recipe.isSpecial()) {
            layout = Layout.SHAPED;
            gw = Math.max(1, Math.min(3, shaped.getWidth()));
            gh = Math.max(1, Math.min(3, shaped.getHeight()));
            cells = new ArrayList<>(views(shaped.getIngredients()));
            while (cells.size() < gw * gh) {
                cells.add(IngredientView.EMPTY);
            }
            if (cells.size() > gw * gh) {
                cells = new ArrayList<>(cells.subList(0, gw * gh));
            }
            rank = 0;
        } else if (recipe instanceof ShapelessRecipe shapeless && !recipe.isSpecial()) {
            cells = views(shapeless.getIngredients());
            layout = cells.size() == 1 ? Layout.SINGLE : (cells.size() >= 2 && cells.size() <= 9 ? Layout.GRID : Layout.NONE);
            rank = cells.size() == 1 ? 2 : (layout == Layout.NONE ? 12 : 1);
        } else if (recipe instanceof SmithingTransformRecipe smithing) {
            SmithingTransformRecipeAccessor acc = (SmithingTransformRecipeAccessor) (Object) smithing;
            layout = Layout.SMITHING;
            cells = List.of(view(acc.getTemplateIngredient()), view(acc.getBaseIngredient()), view(acc.getAdditionIngredient()));
            rank = 3;
        } else if (recipe instanceof AbstractCookingRecipe cooking) {
            layout = Layout.SINGLE;
            cookingTime = cooking.getCookingTime();
            List<IngredientView> list = views(cooking.getIngredients());
            cells = list.isEmpty() ? List.of(IngredientView.EMPTY) : List.of(list.get(0));
            rank = cookingRank(recipe.getType());
        } else if (recipe instanceof StonecutterRecipe stonecutter) {
            layout = Layout.SINGLE;
            List<IngredientView> list = views(stonecutter.getIngredients());
            cells = list.isEmpty() ? List.of(IngredientView.EMPTY) : List.of(list.get(0));
            rank = 9;
        } else {
            NonNullList<Ingredient> baseIngredients;
            try {
                baseIngredients = recipe.getIngredients();
            } catch (RuntimeException e) {
                baseIngredients = null;
            }
            cells = views(baseIngredients);
            if (cells.isEmpty()) {
                cells = reflectedViews(recipe);
            }
            if (recipe.getType() == RecipeType.CRAFTING) {
                if (cells.size() == 1) {
                    layout = Layout.SINGLE;
                    rank = 2;
                } else if (cells.size() >= 2 && cells.size() <= 9) {
                    layout = Layout.GRID;
                    rank = 2;
                } else {
                    layout = Layout.NONE;
                    rank = 12;
                }
            } else if (cells.size() == 1) {
                layout = Layout.SINGLE;
                rank = 10;
            } else if (cells.size() >= 2 && cells.size() <= 9) {
                layout = Layout.COMPACT;
                rank = 10;
            } else {
                layout = Layout.NONE;
                rank = 11;
            }
        }
        ResourceLocation id = recipe.getId();
        if (id == null) {
            id = new ResourceLocation("atlasitems", "unknown");
        }
        return new RecipeView(id, recipe.getType(), result.copy(), layout, gw, gh,
                cells == null ? List.of() : cells, cookingTime, rank);
    }

    private static int cookingRank(RecipeType<?> type) {
        if (type == RecipeType.SMELTING) {
            return 4;
        }
        if (type == RecipeType.BLASTING) {
            return 5;
        }
        if (type == RecipeType.SMOKING) {
            return 6;
        }
        if (type == RecipeType.CAMPFIRE_COOKING) {
            return 7;
        }
        return 8;
    }

    private static List<IngredientView> reflectedViews(Recipe<?> recipe) {
        List<IngredientView> out = new ArrayList<>();
        List<Method> getters = INGREDIENT_GETTERS.computeIfAbsent(recipe.getClass(),
                RecipeIndex::findIngredientGetters);
        for (Method getter : getters) {
            try {
                Object value = getter.invoke(recipe);
                if (value instanceof Ingredient ingredient) {
                    IngredientView view = view(ingredient);
                    if (!view.isEmpty()) {
                        out.add(view);
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        if (!out.isEmpty()) {
            return out;
        }
        List<Field> fields = INGREDIENT_FIELDS.computeIfAbsent(recipe.getClass(),
                RecipeIndex::findIngredientFields);
        for (Field field : fields) {
            try {
                Object value = field.get(recipe);
                if (value instanceof Ingredient ingredient) {
                    IngredientView view = view(ingredient);
                    if (!view.isEmpty()) {
                        out.add(view);
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return out;
    }

    private static List<Method> findIngredientGetters(Class<?> type) {
        Method[] methods;
        try {
            methods = type.getMethods();
        } catch (RuntimeException e) {
            return List.of();
        }
        List<Method> result = new ArrayList<>();
        for (Method method : methods) {
            if (method.getParameterCount() != 0 || method.getReturnType() != Ingredient.class
                    || method.getDeclaringClass() == Object.class) {
                continue;
            }
            result.add(method);
        }
        result.sort(Comparator.comparingInt((Method m) -> getterPriority(m.getName()))
                .thenComparing(Method::getName));
        return List.copyOf(result);
    }

    private static int getterPriority(String name) {
        if ("getIngredient".equals(name)) {
            return 0;
        }
        if ("getContainerIngredient".equals(name)) {
            return 1;
        }
        if ("getTool".equals(name)) {
            return 2;
        }
        return 5;
    }

    private static List<Field> findIngredientFields(Class<?> type) {
        List<Field> result = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            Field[] fields;
            try {
                fields = c.getDeclaredFields();
            } catch (RuntimeException e) {
                break;
            }
            for (Field field : fields) {
                if (field.getType() != Ingredient.class || field.isSynthetic()
                        || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    result.add(field);
                } catch (RuntimeException ignored) {
                }
            }
        }
        result.sort(Comparator.comparingInt((Field f) -> fieldPriority(f.getName()))
                .thenComparing(Field::getName));
        return List.copyOf(result);
    }

    private static int fieldPriority(String name) {
        if ("ingredient".equals(name)) {
            return 0;
        }
        if ("containerIngredient".equals(name)) {
            return 1;
        }
        if ("tool".equals(name)) {
            return 2;
        }
        return 5;
    }

    private static List<IngredientView> views(NonNullList<Ingredient> ingredients) {
        if (ingredients == null) {
            return List.of();
        }
        List<IngredientView> out = new ArrayList<>(ingredients.size());
        for (Ingredient ingredient : ingredients) {
            out.add(view(ingredient));
        }
        return out;
    }

    private static IngredientView view(Ingredient ingredient) {
        if (ingredient == null || ingredient.isEmpty()) {
            return IngredientView.EMPTY;
        }
        ItemStack[] stacks = ingredient.getItems();
        if (stacks == null || stacks.length == 0) {
            return IngredientView.EMPTY;
        }
        List<ItemStack> items = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        int limit = Math.min(stacks.length, 64);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = stacks[i];
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            ItemStack copy = stack.copy();
            copy.setCount(1);
            items.add(copy);
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(copy.getItem());
            ids.add(key != null ? key.toString() : copy.getItem().toString());
        }
        if (items.isEmpty()) {
            return IngredientView.EMPTY;
        }
        Collections.sort(ids);
        return new IngredientView(List.copyOf(items), String.join(",", ids) + "|" + stacks.length);
    }
}
