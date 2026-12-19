package com.odder.mixedrecipes.integrations.emi.mixin;

import com.odder.mixedrecipes.integrations.emi.LockedRecipe;
import com.odder.mixedrecipes.unlocks.client.UnviewedBadge;
import com.odder.mixedrecipes.unlocks.client.UnviewedTabTracker;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.screen.RecipeScreen;
import dev.emi.emi.screen.RecipeTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

@Mixin(value = RecipeScreen.class, remap = false)
public abstract class RecipeScreenMixin {
    @Shadow private Map<EmiRecipeCategory, List<EmiRecipe>> recipes;
    @Shadow private List<RecipeTab> tabs;
    @Shadow private int tabPageSize;
    @Shadow private int tabPage;
    @Shadow private int tab;
    @Shadow private int tabOff;
    @Shadow int x;
    @Shadow int y;

    @Unique
    private final UnviewedTabTracker<EmiRecipeCategory> mixedrecipes$tabTracker = new UnviewedTabTracker<>();

    // The first getName call comes right after the tabs are drawn, and before anything that can overlap them.
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/emi/emi/api/recipe/EmiRecipeCategory;getName()Lnet/minecraft/network/chat/Component;",
                    ordinal = 0
            )
    )
    private void mixedrecipes$renderTabBadges(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        EmiRecipeCategory open = tabs.get(tab).category;
        mixedrecipes$tabTracker.onTabVisible(open, () -> mixedrecipes$recipeIds(open));

        int first = tabPage * tabPageSize;
        for (int i = first; i < tabs.size() && i < first + tabPageSize; i++) {
            EmiRecipeCategory category = tabs.get(i).category;
            if (mixedrecipes$tabTracker.isMarked(category, () -> mixedrecipes$recipeIds(category))) {
                // Same position EMI draws the category icon at.
                UnviewedBadge.draw(g, x + tabOff + (i - first) * 24 + 20, y - 20 - (i == tab ? 2 : 0));
            }
        }
    }

    @Unique
    private Stream<ResourceLocation> mixedrecipes$recipeIds(EmiRecipeCategory category) {
        // A screen reopened from history can still show a recipe as locked after it was unlocked; that isn't a view.
        return recipes.getOrDefault(category, List.of()).stream()
                .filter(recipe -> !(recipe instanceof LockedRecipe))
                .map(EmiRecipe::getId)
                .filter(Objects::nonNull);
    }
}
