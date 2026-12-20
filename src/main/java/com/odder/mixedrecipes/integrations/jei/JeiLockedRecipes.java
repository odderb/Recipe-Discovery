package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.integrations.jei.mixin.RecipeLayoutAccessor;
import com.odder.mixedrecipes.unlocks.client.RecipeGate;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import org.jetbrains.annotations.Nullable;

/** Decides which recipes JEI draws as a {@link LockedRecipeCategory} card. */
public final class JeiLockedRecipes {
    private JeiLockedRecipes() {}

    public static <T> boolean isLocked(IRecipeCategory<T> category, T recipe) {
        return JeiIntegration.isActive() && !RecipeGate.isUnlocked(JeiRecipeIds.get(category, recipe));
    }

    /** The category JEI should build a recipe's layout with. */
    public static <T> IRecipeCategory<T> gate(IRecipeCategory<T> category, T recipe) {
        return isLocked(category, recipe) ? new LockedRecipeCategory<>(category) : category;
    }

    /** Whether a layout was built as a locked card. It stays one until JEI builds the layout again. */
    public static boolean isLocked(IRecipeLayoutDrawable<?> layout) {
        return layout instanceof RecipeLayoutAccessor accessor
                && accessor.mixedrecipes$getActualCategory() instanceof LockedRecipeCategory<?>;
    }

    /**
     * What to show on the bookmark of a locked card: what the real recipe makes. Never an input, as that would give it
     * away; a recipe without outputs can't be bookmarked while it's locked.
     */
    @Nullable
    public static <T> ITypedIngredient<?> bookmarkIcon(IRecipeLayoutDrawable<T> layout, RecipeIngredientRole role) {
        var runtime = JeiIntegration.runtime().orElse(null);
        if (runtime == null || role != RecipeIngredientRole.OUTPUT) return null;

        var outputs = JeiRecipeSlots.read(runtime, layout.getRecipeCategory(), layout.getRecipe()).outputs();
        return outputs.isEmpty() ? null : outputs.getFirst().getFirst();
    }
}
