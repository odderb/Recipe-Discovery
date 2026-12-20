package com.odder.mixedrecipes.integrations.jei.mixin;

import com.odder.mixedrecipes.integrations.jei.JeiIntegration;
import com.odder.mixedrecipes.integrations.jei.JeiListSlot;
import com.odder.mixedrecipes.integrations.jei.JeiStackCache;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.UnviewedBadge;
import com.odder.mixedrecipes.unlocks.client.UnviewedItems;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(targets = {
        "mezz.jei.gui.overlay.ingredients.IngredientListRenderer",
        "mezz.jei.gui.overlay.IngredientListRenderer" // before 19.42
}, remap = false)
public class IngredientListRendererMixin {
    @Shadow @Final private List<JeiListSlot> slots;

    @Inject(method = "render", at = @At("TAIL"))
    private void mixedrecipes$renderBadges(GuiGraphics g, CallbackInfo ci) {
        if (!JeiIntegration.isActive()) return;

        UnviewedItems unviewed = ClientUnviewed.items();
        if (unviewed.isEmpty()) return;

        for (JeiListSlot slot : slots) {
            var element = slot.mixedrecipes$getElement();
            if (element != null && !slot.mixedrecipes$isBlocked() && JeiStackCache.isUnviewed(element, unviewed)) {
                var area = slot.mixedrecipes$getRenderArea();
                UnviewedBadge.draw(g, area.x(), area.y());
            }
        }
    }
}
