package com.odder.mixedrecipes.integrations.jei.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.odder.mixedrecipes.integrations.jei.LockedRecipeCategory;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RecipeLayout.class, remap = false)
public class RecipeLayoutMixin {
    // The locked card is only for drawing. Anything else asking (bookmarks, other mods) would hold on to it.
    @ModifyReturnValue(method = "getRecipeCategory", at = @At("RETURN"))
    private IRecipeCategory<?> mixedrecipes$unwrap(IRecipeCategory<?> original) {
        return original instanceof LockedRecipeCategory<?> locked ? locked.delegate() : original;
    }
}
