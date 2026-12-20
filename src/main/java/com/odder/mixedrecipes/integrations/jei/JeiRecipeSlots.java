package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.MixedRecipes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;

import java.util.List;

/**
 * What a recipe needs and makes, one list of alternatives per non-empty slot. JEI's own API merges all inputs into a
 * single list, which loses which of them are alternatives of each other.
 */
public record JeiRecipeSlots(List<List<ITypedIngredient<?>>> inputs, List<List<ITypedIngredient<?>>> outputs) {
    public static <T> JeiRecipeSlots read(IJeiRuntime runtime, IRecipeCategory<T> category, T recipe) {
        var builder = new JeiSlotCollector(runtime.getIngredientManager());

        try {
            if (category.isHandled(recipe)) {
                category.setRecipe(builder, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup());
            }
        } catch (RuntimeException | LinkageError e) {
            MixedRecipes.LOGGER.debug("JEI category {} failed to describe a recipe", category.getRecipeType().getUid(), e);
        }

        return new JeiRecipeSlots(builder.slots(RecipeIngredientRole.INPUT), builder.slots(RecipeIngredientRole.OUTPUT));
    }
}
