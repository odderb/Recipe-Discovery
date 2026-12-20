package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiListSlot;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.overlay.elements.IElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = {
        "mezz.jei.gui.overlay.ingredients.IngredientListSlot",
        "mezz.jei.gui.overlay.IngredientListSlot" // before 19.42
}, remap = false)
public abstract class IngredientListSlotMixin implements JeiListSlot {
    @Shadow public abstract IElement<?> getElement();
    @Shadow public abstract boolean isBlocked();
    @Shadow public abstract ImmutableRect2i getRenderArea();

    @Override
    public IElement<?> mixedrecipes$getElement() {
        return getElement();
    }

    @Override
    public boolean mixedrecipes$isBlocked() {
        return isBlocked();
    }

    @Override
    public ImmutableRect2i mixedrecipes$getRenderArea() {
        return getRenderArea();
    }
}
