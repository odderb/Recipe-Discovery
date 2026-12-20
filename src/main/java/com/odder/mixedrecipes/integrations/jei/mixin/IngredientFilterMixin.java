package com.odder.mixedrecipes.integrations.jei.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.odder.mixedrecipes.integrations.jei.JeiStackCache;
import mezz.jei.gui.ingredients.IngredientFilter;
import mezz.jei.gui.overlay.elements.IElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = IngredientFilter.class, remap = false)
public class IngredientFilterMixin {
    @ModifyReturnValue(method = "getElements", at = @At("RETURN"))
    private List<IElement<?>> mixedrecipes$hideLocked(List<IElement<?>> original) {
        return JeiStackCache.INSTANCE.itemList(original);
    }
}
