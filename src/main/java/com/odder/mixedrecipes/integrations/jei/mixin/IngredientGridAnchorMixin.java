package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiStackCache;
import mezz.jei.gui.overlay.elements.IElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@link IngredientGridDirtyMixin} for JEI 19.32 to 19.38, before it kept track of outdated layouts itself. */
@Mixin(targets = "mezz.jei.gui.overlay.IngredientGridWithNavigation", remap = false)
public abstract class IngredientGridAnchorMixin {
    @Unique private int mixedrecipes$revision;

    @Shadow public abstract IElement<?> getPageAnchorElement();
    @Shadow public abstract void updateLayoutKeepingPageAnchorVisible(IElement<?> pageAnchorElement);

    @Inject(method = "draw", at = @At("HEAD"))
    private void mixedrecipes$refreshOutdated(CallbackInfo ci) {
        int revision = JeiStackCache.INSTANCE.revision();
        if (revision != mixedrecipes$revision) {
            mixedrecipes$revision = revision;
            updateLayoutKeepingPageAnchorVisible(getPageAnchorElement());
        }
    }
}
