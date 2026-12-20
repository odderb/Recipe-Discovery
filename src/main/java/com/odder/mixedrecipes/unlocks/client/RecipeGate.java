package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Predicate;

/**
 * Backend-agnostic rule for whether a recipe should be shown to the local player in full.
 */
public final class RecipeGate {
    private RecipeGate() {}

    /**
     * Snapshot of the local player's unlock state. Take one per batch of recipes rather than per recipe.
     * <p>
     * Everything is unlocked when there is no player or level, or the player is in creative.
     * Recipes without an id (null) or with a generated one can't be tracked and are always treated as unlocked.
     */
    public static Predicate<ResourceLocation> current() {
        Minecraft mc = Minecraft.getInstance();

        if (mc.player == null || mc.level == null || mc.player.isCreative()) {
            return id -> true;
        }

        var unlocks = mc.player.getData(Attachments.UNLOCKED_RECIPES);
        return id -> id == null || RecipeUtilities.isGenerated(id) || unlocks.contains(id);
    }

    public static boolean isUnlocked(ResourceLocation id) {
        return current().test(id);
    }
}
