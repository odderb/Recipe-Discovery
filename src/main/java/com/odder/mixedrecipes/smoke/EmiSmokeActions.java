package com.odder.mixedrecipes.smoke;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.screen.RecipeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ItemLike;

/** EMI calls used by {@link ClientSmokeTest}. Only touch when EMI is loaded. */
final class EmiSmokeActions {
    private EmiSmokeActions() {}

    /** @return whether EMI opened its recipe screen */
    static boolean openRecipesFor(ItemLike item) {
        EmiApi.displayRecipes(EmiStack.of(item));
        return Minecraft.getInstance().screen instanceof RecipeScreen;
    }
}
