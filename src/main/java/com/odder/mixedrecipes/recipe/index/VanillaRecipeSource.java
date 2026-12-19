package com.odder.mixedrecipes.recipe.index;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.recipe.IngredientRetriever;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import com.odder.mixedrecipes.recipe.handlers.SmithingTransformRecipeHandler;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Builds recipe entries from the server's own {@link RecipeManager}. This is the base of the {@link ServerIndex}:
 * it is available as soon as the server starts and covers players without a recipe viewer.
 */
public class VanillaRecipeSource {
    private final IngredientRetriever ingredientRetriever = new IngredientRetriever();

    public VanillaRecipeSource() {
        ingredientRetriever.registerHandler(SmithingTransformRecipe.class, new SmithingTransformRecipeHandler());
    }

    public List<RecipeEntry> build(RecipeManager recipeManager, RegistryAccess registryAccess) {
        List<RecipeEntry> entries = new ArrayList<>();

        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            if (holder.value().isSpecial()) continue;

            List<List<Item>> requirements = new ArrayList<>();
            for (Ingredient ingredient : ingredientRetriever.getStacks(holder.value())) {
                ItemStack[] stacks = RecipeUtilities.getItemStack(ingredient);

                if (stacks.length == 0) {
                    MixedRecipes.LOGGER.debug("Ingredient returned no item stacks [ingredient={}, recipe={}, id={}]", ingredient.getClass(), holder.value().getClass(), holder.id());
                }

                var oneOf = new LinkedHashSet<Item>();
                for (ItemStack stack : stacks) {
                    if (!stack.isEmpty()) {
                        oneOf.add(stack.getItem());
                    }
                }
                if (!oneOf.isEmpty()) {
                    requirements.add(List.copyOf(oneOf));
                }
            }

            ItemStack result = holder.value().getResultItem(registryAccess);
            List<Item> outputs = result.isEmpty() ? List.of() : List.of(result.getItem());

            // Recipes with no readable inputs are unlocked from the start.
            entries.add(new RecipeEntry(holder.id(), requirements, outputs, requirements.isEmpty()));
        }

        return entries;
    }
}
