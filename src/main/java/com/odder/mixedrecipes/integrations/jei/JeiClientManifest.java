package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.IntegrationFlags;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;
import com.odder.mixedrecipes.recipe.manifest.ManifestOrigin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import vazkii.patchouli.common.book.BookRegistry;

import java.util.*;
import java.util.stream.Stream;

public class JeiClientManifest extends ClientManifest {
    /** Reading a recipe runs its category's layout code, so big packs are spread over several ticks. */
    private static final long BUILD_NANOS_PER_TICK = 10_000_000L;

    /** Steps through one category's recipes. */
    private static final class Cursor<T> {
        final IRecipeCategory<T> category;
        final Iterator<T> recipes;

        Cursor(IRecipeManager manager, IRecipeCategory<T> category) {
            this.category = category;
            // Hidden recipes depend on the player's JEI settings; leaving them out would give everyone a different hash.
            this.recipes = manager.createRecipeLookup(category.getRecipeType()).includeHidden().get().iterator();
        }
    }

    // JEI creates a new recipe manager every time it starts, so identity tells us when there is new data.
    private IRecipeManager lastBuiltFrom;

    private final Deque<IRecipeCategory<?>> remaining = new ArrayDeque<>();
    private final Set<ResourceLocation> collected = new HashSet<>();
    private Cursor<?> current;
    private int unassignedIdCount;

    @Override
    protected ManifestOrigin.Viewer viewer() {
        return ManifestOrigin.Viewer.JEI;
    }

    @Override
    protected boolean isSourceChanged() {
        return JeiIntegration.runtime().filter(runtime -> runtime.getRecipeManager() != lastBuiltFrom).isPresent();
    }

    @Override
    protected void onBuildStarted() {
        clearProgress();
        lastBuiltFrom = JeiIntegration.runtime().orElseThrow().getRecipeManager();

        List<IRecipeCategory<?>> categories = new ArrayList<>(lastBuiltFrom.createRecipeCategoryLookup().includeHidden().get().toList());
        // Players can reorder categories. If two share a recipe id, everyone has to pick the same one.
        categories.sort(Comparator
                .<IRecipeCategory<?>, Boolean>comparing(category -> !isVanilla(category))
                .thenComparing(category -> category.getRecipeType().getUid()));
        remaining.addAll(categories);
    }

    @Override
    protected void onInvalidated() {
        lastBuiltFrom = null;
        clearProgress();
    }

    @Override
    public Object variantOf(ItemStack stack) {
        return JeiIntegration.runtime()
                .map(runtime -> runtime.getIngredientManager().getIngredientHelper(VanillaTypes.ITEM_STACK).getUid(stack, UidContext.Ingredient))
                .orElseGet(stack::getItem);
    }

    @Override
    protected Status tickBuild() {
        IJeiRuntime runtime = JeiIntegration.runtime().orElse(null);
        if (runtime == null || runtime.getRecipeManager() != lastBuiltFrom) {
            // JEI restarted halfway through; start over once it's back.
            invalidate();
            return Status.EMPTY;
        }

        long start = System.nanoTime();
        while (System.nanoTime() - start < BUILD_NANOS_PER_TICK) {
            if (current != null && current.recipes.hasNext()) {
                collectNext(runtime, current);
            } else if (!remaining.isEmpty()) {
                current = new Cursor<>(lastBuiltFrom, remaining.poll());
            } else {
                addPatchouliBooks();
                MixedRecipes.LOGGER.info("{} JEI recipes had no ID", unassignedIdCount);
                clearProgress();
                return Status.READY;
            }
        }
        return Status.BUILDING;
    }

    private <T> void collectNext(IJeiRuntime runtime, Cursor<T> cursor) {
        T recipe = cursor.recipes.next();
        ResourceLocation id = JeiRecipeIds.get(cursor.category, recipe);
        if (id == null) {
            unassignedIdCount++;
            return;
        }
        if (RecipeUtilities.isGenerated(id) || !collected.add(id)) return;

        addRecipe(id);

        JeiRecipeSlots slots = JeiRecipeSlots.read(runtime, cursor.category, recipe);
        for (var input : slots.inputs()) {
            addRequirement(id, items(input));
        }
        for (var output : slots.outputs()) {
            stacks(output).forEach(stack -> addOutput(id, stack));
        }
    }

    private void addPatchouliBooks() {
        if (!IntegrationFlags.PATCHOULI) return;
        BookRegistry.INSTANCE.books.keySet().stream()
                .filter(collected::contains)
                .forEach(this::addDefaultUnlock);
    }

    private void clearProgress() {
        remaining.clear();
        collected.clear();
        current = null;
        unassignedIdCount = 0;
    }

    private static boolean isVanilla(IRecipeCategory<?> category) {
        return category.getRecipeType().getUid().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
    }

    private static List<Item> items(List<ITypedIngredient<?>> slot) {
        return stacks(slot).map(ItemStack::getItem).distinct().toList();
    }

    private static Stream<ItemStack> stacks(List<ITypedIngredient<?>> slot) {
        return slot.stream()
                .flatMap(ingredient -> ingredient.getItemStack().stream())
                .filter(stack -> !stack.isEmpty());
    }
}
