package com.odder.mixedrecipes.mixin;

import com.odder.mixedrecipes.Config;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With unlock toasts on, the mod's own toast covers every unlock, so vanilla's would only repeat it. */
@Mixin(RecipeToast.class)
public class SuppressRecipeToastMixin {
    @Inject(method = "addOrUpdate", at = @At("HEAD"), cancellable = true)
    private static void mixedrecipes$suppress(ToastComponent toasts, RecipeHolder<?> recipe, CallbackInfo ci) {
        if (Config.unlockNotification() == Config.UnlockNotification.TOAST) {
            ci.cancel();
        }
    }
}
