package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiIntegration;
import com.odder.mixedrecipes.integrations.jei.JeiRecipeIds;
import com.odder.mixedrecipes.unlocks.client.RecipeGate;
import com.odder.mixedrecipes.unlocks.client.UnviewedBadge;
import com.odder.mixedrecipes.unlocks.client.UnviewedTabTracker;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeGuiTab;
import mezz.jei.gui.recipes.RecipeGuiTabs;
import mezz.jei.gui.recipes.lookups.IFocusedRecipes;
import mezz.jei.gui.recipes.lookups.ILookupState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Mixin(value = RecipeGuiTabs.class, remap = false)
public abstract class RecipeGuiTabsMixin {
    @Shadow @Final private IRecipeGuiLogic recipeGuiLogic;
    @Shadow @Final private IRecipeManager recipeManager;
    @Shadow @Final private List<RecipeGuiTab> tabs;

    // JEI reuses one recipe screen; a new lookup state is what opening a new screen is for EMI.
    @Unique private ILookupState mixedrecipes$state;
    @Unique private UnviewedTabTracker<IRecipeCategory<?>> mixedrecipes$tabTracker;
    @Unique private IRecipeCategory<?> mixedrecipes$open;
    @Unique private Predicate<ResourceLocation> mixedrecipes$unlockedWhenOpened;

    // After the tabs, before the page buttons and tooltips that can overlap them.
    @Inject(
            method = "draw",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enableDepthTest()V", shift = At.Shift.AFTER)
    )
    private void mixedrecipes$renderTabBadges(Minecraft minecraft, GuiGraphics g, int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (!JeiIntegration.isActive() || !(recipeGuiLogic instanceof RecipeGuiLogicAccessor logic)) return;

        ILookupState state = logic.mixedrecipes$getState();
        if (state != mixedrecipes$state) {
            mixedrecipes$state = state;
            mixedrecipes$tabTracker = new UnviewedTabTracker<>();
            mixedrecipes$open = null;
        }

        IFocusedRecipes<?> openRecipes = state.getFocusedRecipes();
        IRecipeCategory<?> open = openRecipes.getRecipeCategory();
        if (open != mixedrecipes$open) {
            // JEI doesn't redraw a locked card that unlocks while its tab is open; that isn't a view yet.
            mixedrecipes$open = open;
            mixedrecipes$unlockedWhenOpened = RecipeGate.current();
        }
        Predicate<ResourceLocation> shownInFull = mixedrecipes$unlockedWhenOpened;
        mixedrecipes$tabTracker.onTabVisible(open, () ->
                mixedrecipes$ids(open, openRecipes.getRecipes().stream()).filter(shownInFull));

        for (RecipeGuiTab tab : tabs) {
            if (!(tab instanceof RecipeCategoryTabAccessor categoryTab)) continue;

            IRecipeCategory<?> category = categoryTab.mixedrecipes$getCategory();
            if (mixedrecipes$tabTracker.isMarked(category, () -> mixedrecipes$lookup(category))) {
                // Same position JEI draws the category icon at.
                var area = ((RecipeGuiTabAccessor) tab).mixedrecipes$getArea();
                UnviewedBadge.draw(g, area.x() + (area.width() - 16) / 2, area.y() + (area.height() - 16) / 2);
            }
        }
    }

    @Unique
    private Stream<ResourceLocation> mixedrecipes$lookup(IRecipeCategory<?> category) {
        return mixedrecipes$ids(category, recipeManager.createRecipeLookup(category.getRecipeType())
                .limitFocus(mixedrecipes$state.getFocuses().getAllFocuses())
                .get());
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static Stream<ResourceLocation> mixedrecipes$ids(IRecipeCategory<?> category, Stream<?> recipes) {
        var typed = (IRecipeCategory<Object>) category;
        return recipes.map(recipe -> JeiRecipeIds.get(typed, recipe)).filter(Objects::nonNull);
    }
}
