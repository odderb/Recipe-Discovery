package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiPreviewCache;
import mezz.jei.gui.overlay.elements.RecipeBookmarkElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.EnumMap;

/** {@link RecipeBookmarkElementFieldsMixin} for JEI before 19.42. */
@Mixin(value = RecipeBookmarkElement.class, remap = false)
public class RecipeBookmarkElementMapMixin implements JeiPreviewCache {
    @Shadow @Final private EnumMap<?, ?> cache;

    @Override
    public void mixedrecipes$clearPreviews() {
        cache.clear();
    }
}
