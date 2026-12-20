package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.common.transfer.RecipeTransferErrorInternal;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(targets = {
        "mezz.jei.library.recipes.RecipeTransferManager",
        "mezz.jei.common.transfer.RecipeTransferService" // before 19.76
}, remap = false)
public class RecipeTransferMixin {
    // An internal error makes JEI hide the "+" button.
    @Inject(
            method = "transferRecipe(Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;Lmezz/jei/api/gui/IRecipeLayoutDrawable;Lnet/minecraft/world/entity/player/Player;ZZ)Ljava/util/Optional;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void mixedrecipes$blockLocked(
            AbstractContainerScreen<?> screen,
            IRecipeLayoutDrawable<?> recipeLayout,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<Optional<IRecipeTransferError>> cir
    ) {
        if (JeiLockedRecipes.isLocked(recipeLayout)) {
            cir.setReturnValue(Optional.of(RecipeTransferErrorInternal.INSTANCE));
        }
    }
}
