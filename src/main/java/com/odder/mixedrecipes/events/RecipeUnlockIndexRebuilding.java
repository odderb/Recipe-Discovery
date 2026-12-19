package com.odder.mixedrecipes.events;

import com.odder.mixedrecipes.recipe.index.ServerIndex;
import net.neoforged.bus.api.Event;

/**
 * Posted on the server after the {@link ServerIndex} rebuilds its vanilla base (server start and datapack reload).
 * Client manifest entries are merged in afterwards.
 */
public class RecipeUnlockIndexRebuilding extends Event {
    public final ServerIndex recipeIndex;

    public RecipeUnlockIndexRebuilding(ServerIndex index) {
        this.recipeIndex = index;
    }
}
