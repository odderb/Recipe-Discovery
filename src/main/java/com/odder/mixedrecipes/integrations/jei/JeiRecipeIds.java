package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.recipe.RecipeUtilities;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Ids of JEI's recipes. Recipes JEI makes up itself get a "/" in front of their id, see
 * {@link RecipeUtilities#isGenerated}. Older versions don't do that yet, so this adds it for them; their tag listings
 * would even share ids with real recipes otherwise.
 */
public final class JeiRecipeIds {
    private static final String TAG_CATEGORY_PREFIX = "tag_recipes/";

    private static final Set<ResourceLocation> GENERATED_CATEGORIES = Set.of(
            RecipeTypes.ANVIL.getUid(),
            RecipeTypes.GRINDSTONE.getUid(),
            RecipeTypes.COMPOSTING.getUid()
    );

    private JeiRecipeIds() {}

    @Nullable
    public static <T> ResourceLocation get(IRecipeCategory<T> category, T recipe) {
        ResourceLocation id = category.getRegistryName(recipe);
        if (id == null || RecipeUtilities.isGenerated(id)) return id;
        return isGeneratedCategory(category.getRecipeType().getUid()) || isGeneratedCrafting(id.getPath()) ? id.withPrefix("/") : id;
    }

    private static boolean isGeneratedCategory(ResourceLocation category) {
        return GENERATED_CATEGORIES.contains(category) || category.getPath().startsWith(TAG_CATEGORY_PREFIX);
    }

    private static boolean isGeneratedCrafting(String path) {
        return path.startsWith("jei.tipped.arrow.") || path.startsWith("jei.shield.decoration.") || path.contains("/jei_samples/");
    }
}
