package com.odder.mixedrecipes.recipe;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.*;

public class RecipeUtilities {
    /**
     * Whether a recipe viewer made this id up, for a display that isn't a real recipe (composting, tags, tipped
     * arrows...). Viewers mark those with a leading slash. They can't be unlocked, so they are never tracked or locked.
     * <p>
     * EMI marks brewing the same way because it isn't in the recipe manager, but it's real progression, so it unlocks
     * through its ingredients like any other recipe. JEI's brewing recipes have no slash.
     */
    public static boolean isGenerated(ResourceLocation recipeId) {
        return recipeId.getPath().startsWith("/") && !isEmiBrewing(recipeId);
    }

    private static boolean isEmiBrewing(ResourceLocation recipeId) {
        return recipeId.getNamespace().equals("emi") && recipeId.getPath().startsWith("/brewing/");
    }

    public static ItemStack[] getItemStack(Ingredient ingredient) {
        var items = ingredient.getItems();
        var custom = ingredient.getCustomIngredient();
        if (custom != null) {
            items = custom.toVanilla().getItems();
        }
        return items;
    }

    public static List<RecipeHolder<?>> getRecipes(RecipeManager manager, Collection<ResourceLocation> locations) {
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (ResourceLocation loc : locations) {
            manager.byKey(loc).ifPresent(recipes::add);
        }
        return recipes;
    }
}
