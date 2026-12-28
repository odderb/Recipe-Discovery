package com.odder.mixedrecipes.integrations.emi;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.IntegrationFlags;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;
import com.odder.mixedrecipes.recipe.manifest.ManifestOrigin;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;

import java.util.*;

public class EmiClientManifest extends ClientManifest {
    private static final Set<ResourceLocation> IGNORED_CATEGORIES = new HashSet<>(List.of(
            ResourceLocation.fromNamespaceAndPath("emi", "anvil_repairing"),
            ResourceLocation.fromNamespaceAndPath("emi", "tag"),
            ResourceLocation.fromNamespaceAndPath("emi", "grinding"),
            ResourceLocation.fromNamespaceAndPath("emi", "world_interaction") // TODO: remove this when we have a way to detect it
    ));

    // EMI replaces its recipe manager instance on every reload, so identity tells us when there is new data.
    private EmiRecipeManager lastBuiltFrom;

    @Override
    protected ManifestOrigin.Viewer viewer() {
        return ManifestOrigin.Viewer.EMI;
    }

    @Override
    protected boolean isSourceChanged() {
        if (!EmiReloadManager.isLoaded()) return false;
        EmiRecipeManager current = EmiApi.getRecipeManager();
        // EMI swaps in an empty placeholder manager when it clears data (e.g. on disconnect).
        if (current.getRecipes().isEmpty()) return false;
        return current != lastBuiltFrom;
    }

    @Override
    protected void onBuildStarted() {
        lastBuiltFrom = EmiApi.getRecipeManager();
    }

    @Override
    protected void onInvalidated() {
        lastBuiltFrom = null;
    }

    @Override
    public Object variantOf(ItemStack stack) {
        return EmiStack.of(stack);
    }

    @Override
    protected Status tickBuild() {
        if (!EmiReloadManager.isLoaded()) {
            return Status.BUILDING;
        }

        int unassignedIdCount = 0;
        HashMap<String, Integer> specialTypes = new HashMap<>();

        var recipes = EmiApi.getRecipeManager().getRecipes();
        for (var recipe : recipes) {
            if (recipe.getId() == null) {
                unassignedIdCount += 1;
                continue;
            }

            specialTypes.merge(recipe.getCategory().getId().toLanguageKey(), 1, Integer::sum);

            // TODO: track these (sooon), until then everyone has them unlocked
            if (RecipeUtilities.isGenerated(recipe.getId())) continue;

            addRecipe(recipe.getId());
            if (IGNORED_CATEGORIES.contains(recipe.getCategory().getId())) {
                addDefaultUnlock(recipe.getId());
            }

            for (var input : recipe.getInputs()) {
                var items = input.getEmiStacks()
                        .stream()
                        .map(EmiStack::getItemStack)
                        .filter(stack -> !stack.isEmpty())
                        .map(ItemStack::getItem)
                        .distinct()
                        .toList();

                addRequirement(recipe.getId(), items);
            }

            for (var output : recipe.getOutputs()) {
                addOutput(recipe.getId(), output.getItemStack());
            }
        }

        if (IntegrationFlags.PATCHOULI) {
            var books = BookRegistry.INSTANCE.books
                    .values()
                    .stream()
                    .toList();

            MixedRecipes.LOGGER.info("There are {} Patchouli books..", books.size());

            for (Book book : books) {
                Optional.ofNullable(EmiApi.getRecipeManager().getRecipe(book.id)).ifPresent(recipe -> {
                    addDefaultUnlock(recipe.getId());
                    MixedRecipes.LOGGER.debug("Patchouli detected, registering book recipe {}", recipe.getId());
                });
            }
        }

        MixedRecipes.LOGGER.warn("{}/{} recipes had no ID", unassignedIdCount, recipes.size());

        for (var type : specialTypes.keySet()) {
            MixedRecipes.LOGGER.debug("Special type {} had count: {}", type, specialTypes.get(type));
        }

        return Status.READY;
    }
}
