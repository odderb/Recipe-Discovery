package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiStackCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lays out the item list, bookmarks and lookup history again when they're outdated. JEI's own change listeners aren't an
 * option for bookmarks: they also turn the bookmark overlay back on if the player hid it.
 */
@Mixin(targets = {
        "mezz.jei.gui.overlay.ingredients.IngredientGridWithNavigation",
        "mezz.jei.gui.overlay.IngredientGridWithNavigation" // before 19.42
}, remap = false)
public class IngredientGridDirtyMixin {
    @Shadow private boolean layoutDirty;

    @Unique private int mixedrecipes$revision;

    @Inject(method = "updateLayoutIfDirty", at = @At("HEAD"))
    private void mixedrecipes$refreshOutdated(CallbackInfo ci) {
        int revision = JeiStackCache.INSTANCE.revision();
        if (revision != mixedrecipes$revision) {
            mixedrecipes$revision = revision;
            layoutDirty = true;
        }
    }
}
