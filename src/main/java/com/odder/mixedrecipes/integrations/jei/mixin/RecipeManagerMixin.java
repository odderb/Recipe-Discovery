package com.odder.mixedrecipes.integrations.jei.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import com.odder.mixedrecipes.integrations.jei.LockedRecipeCategory;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.library.recipes.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/** Every recipe JEI draws, wherever it's shown, has its layout created by one of these three methods. */
@Mixin(value = RecipeManager.class, remap = false)
public class RecipeManagerMixin {
    @ModifyVariable(
            method = {
                    "createRecipeLayoutDrawableOrShowError",
                    "createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;)Ljava/util/Optional;",
                    "createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;"
            },
            at = @At("HEAD"),
            argsOnly = true,
            require = 3
    )
    private IRecipeCategory<Object> mixedrecipes$lock(IRecipeCategory<Object> category, @Local(argsOnly = true) Object recipe) {
        return JeiLockedRecipes.gate(category, recipe);
    }

    // Decorators from other mods draw on top of the recipe and could reveal what the card hides.
    @ModifyExpressionValue(
            method = {
                    "createRecipeLayoutDrawableOrShowError",
                    "createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;)Ljava/util/Optional;",
                    "createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;"
            },
            at = @At(value = "INVOKE", target = "Lmezz/jei/library/recipes/RecipeManager;getRecipeCategoryDecorators(Lmezz/jei/api/recipe/RecipeType;)Ljava/util/List;"),
            require = 3
    )
    private List<?> mixedrecipes$skipDecorators(List<?> original, @Local(argsOnly = true) IRecipeCategory<?> category) {
        return category instanceof LockedRecipeCategory<?> ? List.of() : original;
    }
}
