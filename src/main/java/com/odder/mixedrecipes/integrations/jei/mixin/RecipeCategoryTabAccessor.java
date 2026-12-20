package com.odder.mixedrecipes.integrations.jei.mixin;

import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.gui.recipes.RecipeCategoryTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RecipeCategoryTab.class, remap = false)
public interface RecipeCategoryTabAccessor {
    @Accessor("category")
    IRecipeCategory<?> mixedrecipes$getCategory();
}
