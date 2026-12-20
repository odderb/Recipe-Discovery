package com.odder.mixedrecipes.smoke;

import com.odder.mixedrecipes.integrations.jei.JeiIntegration;
import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import com.odder.mixedrecipes.integrations.jei.JeiRecipeSlots;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.gui.bookmarks.RecipeBookmark;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/**
 * JEI calls used by {@link ClientSmokeTest}. Only touch when JEI is loaded. Has to run on every JEI version we support,
 * hence the deprecated calls.
 */
@SuppressWarnings("removal")
final class JeiSmokeActions {
    private static final ResourceLocation DIAMOND_BLOCK = ResourceLocation.withDefaultNamespace("diamond_block");

    private JeiSmokeActions() {}

    /** @return whether JEI opened its recipe screen */
    static boolean openRecipesFor(Item item) {
        IJeiRuntime runtime = JeiIntegration.runtime().orElseThrow();
        runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(item)));
        return Minecraft.getInstance().screen == runtime.getRecipesGui();
    }

    /**
     * Checks the item list and recipe layouts of a player who has only seen oak logs.
     *
     * @return what's wrong, if anything
     */
    static Optional<String> findProblem(ResourceLocation unlockedRecipe) {
        IJeiRuntime runtime = JeiIntegration.runtime().orElse(null);
        if (runtime == null) return Optional.of("JEI has no runtime");

        List<ItemStack> stacks = runtime.getIngredientFilter().getFilteredIngredients(VanillaTypes.ITEM_STACK);
        List<Item> listed = stacks.stream().map(ItemStack::getItem).toList();
        if (!listed.contains(Items.OAK_LOG)) return Optional.of("JEI's item list is missing a seen item");
        if (!listed.contains(Items.OAK_PLANKS)) return Optional.of("JEI's item list is missing a craftable item");
        if (listed.contains(Items.DIAMOND_BLOCK)) return Optional.of("JEI's item list shows a locked item");
        if (!ClientUnviewed.items().contains(stacks.getFirst())) return Optional.of("JEI's item list doesn't start with unviewed items");

        if (isLocked(runtime, unlockedRecipe)) return Optional.of("JEI shows " + unlockedRecipe + " as locked");
        if (!isLocked(runtime, DIAMOND_BLOCK)) return Optional.of("JEI shows " + DIAMOND_BLOCK + " as unlocked");

        // JEI generates these itself, so there is nothing to unlock.
        for (String category : List.of("compost", "anvil", "grindstone", "tag_recipes/")) {
            Optional<String> problem = findLockedIn(runtime, category);
            if (problem.isPresent()) return problem;
        }

        var diamondBlock = createLayout(runtime, DIAMOND_BLOCK);
        int inputs = countInputs(runtime, diamondBlock);
        if (inputs != 9) return Optional.of("JEI reports " + inputs + " inputs for " + DIAMOND_BLOCK);
        Optional<Item> icon = bookmarkIcon(runtime, diamondBlock);
        if (icon.filter(Items.DIAMOND_BLOCK::equals).isEmpty()) return Optional.of("JEI bookmarks " + DIAMOND_BLOCK + " as " + icon);
        return Optional.empty();
    }

    private static Optional<String> findLockedIn(IJeiRuntime runtime, String categoryPath) {
        return runtime.getRecipeManager().createRecipeCategoryLookup().get()
                .filter(category -> category.getRecipeType().getUid().getPath().startsWith(categoryPath))
                .filter(category -> hasLocked(runtime, category))
                .map(category -> "JEI shows generated recipes as locked in " + category.getRecipeType().getUid())
                .findFirst();
    }

    private static <T> boolean hasLocked(IJeiRuntime runtime, IRecipeCategory<T> category) {
        return runtime.getRecipeManager().createRecipeLookup(category.getRecipeType()).get()
                .anyMatch(recipe -> JeiLockedRecipes.isLocked(category, recipe));
    }

    private static boolean isLocked(IJeiRuntime runtime, ResourceLocation recipeId) {
        return JeiLockedRecipes.isLocked(createLayout(runtime, recipeId));
    }

    private static IRecipeLayoutDrawable<?> createLayout(IJeiRuntime runtime, ResourceLocation recipeId) {
        var manager = runtime.getRecipeManager();
        var category = manager.getRecipeCategory(RecipeTypes.CRAFTING);
        var recipe = manager.createRecipeLookup(RecipeTypes.CRAFTING).get()
                .filter(holder -> holder.id().equals(recipeId))
                .findFirst()
                .orElseThrow();
        return manager.createRecipeLayoutDrawable(category, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
                .orElseThrow();
    }

    /** Versions before 19.57 merge the slots of a recipe, which would make 9 diamonds look like 1 requirement. */
    private static <T> int countInputs(IJeiRuntime runtime, IRecipeLayoutDrawable<T> layout) {
        return JeiRecipeSlots.read(runtime, layout.getRecipeCategory(), layout.getRecipe()).inputs().size();
    }

    /** The item on the bookmark JEI makes for a recipe. Its factory method got another parameter in 19.52. */
    private static Optional<Item> bookmarkIcon(IJeiRuntime runtime, IRecipeLayoutDrawable<?> layout) {
        try {
            for (Method method : RecipeBookmark.class.getMethods()) {
                if (!method.getName().equals("create")) continue;
                Object[] args = new Object[method.getParameterCount()];
                args[0] = layout;
                args[1] = runtime.getIngredientManager();
                var bookmark = (RecipeBookmark<?, ?>) method.invoke(null, args);
                return Optional.ofNullable(bookmark).flatMap(b -> b.getDisplayIngredient().getItemStack()).map(ItemStack::getItem);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return Optional.empty();
    }
}
