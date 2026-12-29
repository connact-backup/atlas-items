package com.atlasitems;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

public final class HotbarPresets {
    public static final int COUNT = 7;
    public static final int SLOTS = 9;
    private static final String KEY_PREFIX = "preset";

    private static HotbarPresets instance;

    private final List<List<ItemStack>> presets = new ArrayList<>(COUNT);
    private boolean loaded;

    private HotbarPresets() {
        for (int i = 0; i < COUNT; i++) {
            presets.add(null);
        }
    }

    public static synchronized HotbarPresets get() {
        if (instance == null) {
            instance = new HotbarPresets();
            instance.load();
        }
        return instance;
    }

    public boolean has(int index) {
        return index >= 0 && index < COUNT && presets.get(index) != null;
    }

    public List<ItemStack> copyOf(int index) {
        if (!has(index)) {
            return null;
        }
        List<ItemStack> stored = presets.get(index);
        List<ItemStack> copy = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = i < stored.size() ? stored.get(i) : ItemStack.EMPTY;
            copy.add(stack.copy());
        }
        return copy;
    }

    public void save(int index, List<ItemStack> hotbar) {
        if (index < 0 || index >= COUNT) {
            return;
        }
        List<ItemStack> stored = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = hotbar != null && i < hotbar.size() ? hotbar.get(i) : null;
            stored.add(stack == null ? ItemStack.EMPTY : stack.copy());
        }
        presets.set(index, stored);
        saveToDisk();
    }

    public boolean delete(int index) {
        if (!has(index)) {
            return false;
        }
        presets.set(index, null);
        saveToDisk();
        return true;
    }

    private Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("atlasitems_presets.dat");
    }

    private void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = path();
        if (!Files.isRegularFile(file)) {
            return;
        }
        CompoundTag root;
        try {
            root = NbtIo.readCompressed(file.toFile());
        } catch (IOException | RuntimeException ignored) {
            return;
        }
        if (root == null) {
            return;
        }
        for (int i = 0; i < COUNT; i++) {
            String key = KEY_PREFIX + i;
            if (!root.contains(key, Tag.TAG_LIST)) {
                continue;
            }
            ListTag list = root.getList(key, Tag.TAG_COMPOUND);
            if (list.isEmpty()) {
                continue;
            }
            List<ItemStack> preset = new ArrayList<>(SLOTS);
            for (int slot = 0; slot < SLOTS; slot++) {
                ItemStack stack = ItemStack.EMPTY;
                if (slot < list.size()) {
                    try {
                        ItemStack parsed = ItemStack.of(list.getCompound(slot));
                        if (parsed != null && !parsed.isEmpty()) {
                            stack = parsed;
                        }
                    } catch (RuntimeException ignored) {
                        stack = ItemStack.EMPTY;
                    }
                }
                preset.add(stack);
            }
            presets.set(i, preset);
        }
    }

    private void saveToDisk() {
        CompoundTag root = new CompoundTag();
        for (int i = 0; i < COUNT; i++) {
            List<ItemStack> preset = presets.get(i);
            if (preset == null) {
                continue;
            }
            ListTag list = new ListTag();
            for (int slot = 0; slot < SLOTS; slot++) {
                ItemStack stack = slot < preset.size() ? preset.get(slot) : ItemStack.EMPTY;
                list.add(stack.save(new CompoundTag()));
            }
            root.put(KEY_PREFIX + i, list);
        }
        Path file = path();
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            NbtIo.writeCompressed(root, file.toFile());
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
