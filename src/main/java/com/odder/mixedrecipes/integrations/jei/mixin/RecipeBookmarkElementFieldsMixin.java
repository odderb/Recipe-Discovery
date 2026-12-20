package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiPreviewCache;
import mezz.jei.common.gui.IngredientsTooltipComponent;
import mezz.jei.gui.overlay.bookmarks.PreviewTooltipComponent;
import mezz.jei.gui.overlay.elements.RecipeBookmarkElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = RecipeBookmarkElement.class, remap = false)
public class RecipeBookmarkElementFieldsMixin<R> implements JeiPreviewCache {
    @Shadow private PreviewTooltipComponent<R> previewTooltipComponent;
    @Shadow private IngredientsTooltipComponent ingredientsTooltipComponent;

    @Override
    public void mixedrecipes$clearPreviews() {
        previewTooltipComponent = null;
        ingredientsTooltipComponent = null;
    }
}
