package com.odder.mixedrecipes.mixin;

import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.UnviewedBadge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(RecipeButton.class)
public abstract class RecipeButtonHighlightMixin {
    @Shadow
    protected abstract List<RecipeHolder<?>> getOrderedRecipes();

    @Shadow
    private int currentIndex;

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void mixedrecipes$renderRecipeHighlight(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        RecipeButton self = (RecipeButton)(Object)this;
        if (ClientUnviewed.isUnviewed(getOrderedRecipes().get(this.currentIndex).id())) {
            UnviewedBadge.draw(g, self.getX() + 4, self.getY() + 4);
        }
    }
}
