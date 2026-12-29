package com.atlasitems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;

@Mixin(SmithingTransformRecipe.class)
public interface SmithingTransformRecipeAccessor {
    @Accessor("template")
    Ingredient getTemplateIngredient();

    @Accessor("base")
    Ingredient getBaseIngredient();

    @Accessor("addition")
    Ingredient getAdditionIngredient();
}
