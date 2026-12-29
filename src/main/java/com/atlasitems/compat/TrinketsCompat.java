package com.atlasitems.compat;

import java.lang.reflect.Field;

import net.fabricmc.loader.api.FabricLoader;

public final class TrinketsCompat {
    private static final boolean TRINKETS_LOADED = FabricLoader.getInstance().isModLoaded("trinkets");
    private static final Field[] SELECTION_FIELDS;
    private static final Field[] BOUNDS_FIELDS;
    private static final Object EMPTY_BOUNDS;

    static {
        Field[] selectionFields = null;
        Field[] boundsFields = null;
        Object emptyBounds = null;
        if (TRINKETS_LOADED) {
            try {
                Class<?> client = Class.forName("dev.emi.trinkets.TrinketsClient");
                Class<?> manager = Class.forName("dev.emi.trinkets.TrinketScreenManager");
                selectionFields = new Field[] {
                        client.getField("activeGroup"),
                        client.getField("activeType"),
                        client.getField("quickMoveGroup"),
                        client.getField("quickMoveType"),
                        manager.getField("group"),
                        manager.getField("quickMoveGroup")
                };
                Field[] bounds = {
                        manager.getField("currentBounds"),
                        manager.getField("typeBounds"),
                        manager.getField("quickMoveBounds"),
                        manager.getField("quickMoveTypeBounds")
                };
                try {
                    emptyBounds = bounds[0].getType()
                            .getConstructor(int.class, int.class, int.class, int.class)
                            .newInstance(0, 0, 0, 0);
                    boundsFields = bounds;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                selectionFields = null;
            }
        }
        SELECTION_FIELDS = selectionFields;
        BOUNDS_FIELDS = boundsFields;
        EMPTY_BOUNDS = emptyBounds;
    }

    private TrinketsCompat() {
    }

    public static void clearSelection() {
        if (SELECTION_FIELDS == null) {
            return;
        }
        try {
            for (Field field : SELECTION_FIELDS) {
                field.set(null, null);
            }
            if (BOUNDS_FIELDS != null) {
                for (Field field : BOUNDS_FIELDS) {
                    field.set(null, EMPTY_BOUNDS);
                }
            }
        } catch (IllegalAccessException | RuntimeException ignored) {
        }
    }
}
