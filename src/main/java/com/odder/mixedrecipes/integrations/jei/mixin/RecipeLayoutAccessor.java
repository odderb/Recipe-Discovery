package com.odder.mixedrecipes.integrations.jei.mixin;

import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RecipeLayout.class, remap = false)
public interface RecipeLayoutAccessor {
    @Accessor("recipeCategory")
    IRecipeCategory<?> mixedrecipes$getActualCategory();
}
