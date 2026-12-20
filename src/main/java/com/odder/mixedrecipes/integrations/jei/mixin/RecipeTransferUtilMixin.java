package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiLockedRecipes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferManager;
import mezz.jei.common.transfer.RecipeTransferErrorInternal;
import mezz.jei.common.transfer.RecipeTransferUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** {@link RecipeTransferMixin} for JEI before 19.52. */
@Mixin(value = RecipeTransferUtil.class, remap = false)
public class RecipeTransferUtilMixin {
    @Inject(
            method = "transferRecipe(Lmezz/jei/api/recipe/transfer/IRecipeTransferManager;Lnet/minecraft/world/inventory/AbstractContainerMenu;Lmezz/jei/api/gui/IRecipeLayoutDrawable;Lnet/minecraft/world/entity/player/Player;ZZ)Ljava/util/Optional;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void mixedrecipes$blockLocked(
            IRecipeTransferManager manager,
            AbstractContainerMenu container,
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
