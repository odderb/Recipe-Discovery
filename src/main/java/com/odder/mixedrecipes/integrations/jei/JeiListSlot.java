package com.odder.mixedrecipes.integrations.jei;

import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.overlay.elements.IElement;
import org.jetbrains.annotations.Nullable;

/** A slot of JEI's item list. JEI 19.42 moved its class to another package, so it can't be used directly. */
public interface JeiListSlot {
    @Nullable
    IElement<?> mixedrecipes$getElement();

    boolean mixedrecipes$isBlocked();

    ImmutableRect2i mixedrecipes$getRenderArea();
}
