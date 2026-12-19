package com.odder.mixedrecipes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import net.minecraft.client.gui.screens.recipebook.GhostRecipe;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(RecipeBookComponent.class)
public class RecipeBookComponentClearHighlightMixin {
    @Inject(
            method = "mouseClicked",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/recipebook/GhostRecipe;clear()V"
            )
    )
    private void mixedrecipes$onRecipeClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir, @Local RecipeHolder<?> lastClickedRecipe) {
        ClientUnviewed.markViewed(List.of(lastClickedRecipe.id()));
    }
}

