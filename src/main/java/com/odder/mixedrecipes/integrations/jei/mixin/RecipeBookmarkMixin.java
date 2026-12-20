package com.odder.mixedrecipes.integrations.jei.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.gui.bookmarks.RecipeBookmark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RecipeBookmark.class, remap = false)
public class RecipeBookmarkMixin {
    // JEI picks a bookmark's icon from the layout's slots, but a locked card has no output slot.
    @WrapOperation(
            method = "create",
            at = @At(value = "INVOKE", target = "Lmezz/jei/gui/bookmarks/RecipeBookmark;findFirst(Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lmezz/jei/api/recipe/RecipeIngredientRole;)Lmezz/jei/api/ingredients/ITypedIngredient;"),
            require = 2
    )
    private static ITypedIngredient<?> mixedrecipes$findLockedIcon(
            IRecipeSlotsView slots,
            RecipeIngredientRole role,
            Operation<ITypedIngredient<?>> original,
            @Local(argsOnly = true) IRecipeLayoutDrawable<?> layout
    ) {
        return JeiLockedRecipes.isLocked(layout) ? JeiLockedRecipes.bookmarkIcon(layout, role) : original.call(slots, role);
    }
}
