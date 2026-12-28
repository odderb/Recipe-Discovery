package com.odder.mixedrecipes.recipe.index;

import com.odder.mixedrecipes.Config;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Recipes the server config says are always unlocked, by namespace, recipe type or id.
 * A snapshot of the config, taken when the index is rebuilt.
 */
final class UngatedRecipes implements Predicate<ResourceLocation> {
    static final UngatedRecipes NONE = new UngatedRecipes(null, Set.of(), Set.of(), Set.of());

    private final RecipeManager recipeManager;
    private final Set<String> namespaces;
    private final Set<ResourceLocation> types;
    private final Set<ResourceLocation> ids;

    private UngatedRecipes(RecipeManager recipeManager, Set<String> namespaces, Set<ResourceLocation> types, Set<ResourceLocation> ids) {
        this.recipeManager = recipeManager;
        this.namespaces = namespaces;
        this.types = types;
        this.ids = ids;
    }

    static UngatedRecipes fromConfig(RecipeManager recipeManager) {
        if (!Config.Server.SPEC.isLoaded()) return NONE;
        return new UngatedRecipes(
                recipeManager,
                Set.copyOf(Config.Server.UNGATED_NAMESPACES.get()),
                parse(Config.Server.UNGATED_RECIPE_TYPES.get()),
                parse(Config.Server.UNGATED_RECIPES.get()));
    }

    boolean isEmpty() {
        return namespaces.isEmpty() && types.isEmpty() && ids.isEmpty();
    }

    @Override
    public boolean test(ResourceLocation id) {
        if (ids.contains(id) || namespaces.contains(id.getNamespace())) return true;
        if (types.isEmpty() || recipeManager == null) return false;
        return recipeManager.byKey(id)
                .map(holder -> BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()))
                .filter(types::contains)
                .isPresent();
    }

    private static Set<ResourceLocation> parse(Collection<? extends String> values) {
        return values.stream().map(ResourceLocation::tryParse).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
    }
}
