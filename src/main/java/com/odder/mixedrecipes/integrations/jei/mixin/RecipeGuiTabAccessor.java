package com.odder.mixedrecipes.integrations.jei.mixin;

import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.recipes.RecipeGuiTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RecipeGuiTab.class, remap = false)
public interface RecipeGuiTabAccessor {
    @Accessor("area")
    ImmutableRect2i mixedrecipes$getArea();
}
