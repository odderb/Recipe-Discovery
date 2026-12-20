package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiStackCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@link IngredientGridDirtyMixin} for JEI before 19.32. */
@Mixin(targets = "mezz.jei.gui.overlay.IngredientGridWithNavigation", remap = false)
public abstract class IngredientGridDirectMixin {
    @Unique private int mixedrecipes$revision;

    @Shadow public abstract void updateLayout(boolean resetToFirstPage);

    @Inject(method = "draw", at = @At("HEAD"))
    private void mixedrecipes$refreshOutdated(CallbackInfo ci) {
        int revision = JeiStackCache.INSTANCE.revision();
        if (revision != mixedrecipes$revision) {
            mixedrecipes$revision = revision;
            updateLayout(false);
        }
    }
}
