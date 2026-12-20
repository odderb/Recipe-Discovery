package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import com.odder.mixedrecipes.integrations.jei.JeiPreviewCache;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.gui.bookmarks.RecipeBookmark;
import mezz.jei.gui.overlay.elements.RecipeBookmarkElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** JEI keeps a bookmark's preview for the whole session, so it has to be thrown out when the recipe unlocks. */
@Mixin(value = RecipeBookmarkElement.class, remap = false)
public abstract class RecipeBookmarkElementMixin<R, I> {
    @Shadow @Final private RecipeBookmark<R, I> recipeBookmark;
    @Shadow private Optional<IRecipeLayoutDrawable<R>> cachedLayoutDrawable;

    @Unique private boolean mixedrecipes$wasLocked;

    @Inject(method = "getTooltip*", at = @At("HEAD"))
    private void mixedrecipes$beforeTooltip(CallbackInfo ci) {
        mixedrecipes$dropOutdatedPreview();
    }

    // Which of these exist depends on the version: clicks are handled by handleClick in older ones, then prepareAction.
    @Inject(method = {"getInteractivePreview", "prepareAction", "handleClick"}, at = @At("HEAD"))
    private void mixedrecipes$beforeUse(CallbackInfoReturnable<?> cir) {
        mixedrecipes$dropOutdatedPreview();
    }

    @Unique
    private void mixedrecipes$dropOutdatedPreview() {
        boolean locked = JeiLockedRecipes.isLocked(recipeBookmark.getRecipeCategory(), recipeBookmark.getRecipe());
        if (locked == mixedrecipes$wasLocked) return;

        mixedrecipes$wasLocked = locked;
        ((JeiPreviewCache) this).mixedrecipes$clearPreviews();
        cachedLayoutDrawable = null;
    }
}
