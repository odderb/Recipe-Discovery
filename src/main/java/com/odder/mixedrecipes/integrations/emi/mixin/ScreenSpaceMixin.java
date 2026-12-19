package com.odder.mixedrecipes.integrations.emi.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.odder.mixedrecipes.integrations.StackCacheManager;
import com.odder.mixedrecipes.integrations.emi.EmiStackCache;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.UnviewedBadge;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;

@Mixin(value = EmiScreenManager.ScreenSpace.class, priority = 2000, remap = false)
public abstract class ScreenSpaceMixin {
    @Unique
    private static final EmiStackCache EMI_STACK_CACHE = new EmiStackCache();

    @WrapMethod(method = "getStacks")
    private List<? extends EmiIngredient> mixedrecipes$getStacks(Operation<List<? extends EmiIngredient>> op) {
        var original = op.call();

        EmiScreenManager.ScreenSpace self = (EmiScreenManager.ScreenSpace)((Object)this);

        // update what EMI was going to return, stack cache handles the rest.
        EMI_STACK_CACHE.updateLastEmiProvided(self.getType(), original);

        var cached = EMI_STACK_CACHE.getStacks(self.getType());

        if (cached.isPresent()) {
            return cached.get();
        }

        return original;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void mixedrecipes$render(EmiDrawContext context, int mouseX, int mouseY, float delta, int startIndex, CallbackInfo ci) {
        EmiScreenManager.ScreenSpace self = (EmiScreenManager.ScreenSpace)((Object)this);
        Set<Item> unviewed = ClientUnviewed.items();

        if (unviewed.isEmpty()) return;

        int i = startIndex;
        List<? extends EmiIngredient> stacks = self.getStacks();
        // TODO: use the native EMI apis
        GuiGraphics g = context.raw();
        outer: for (int yo = 0; yo < self.th; yo++) {
            for (int xo = 0; xo < self.getWidth(yo); xo++) {
                if (i >= stacks.size()) {
                    break outer;
                }
                int cx = self.getX(xo, yo);
                int cy = self.getY(xo, yo);
                int x = cx;
                int y = cy;
                EmiIngredient stack = stacks.get(i++);
                boolean highlight = stack.getEmiStacks().stream().anyMatch(ingredient ->
                        unviewed.contains(ingredient.getItemStack().getItem()));

                if (highlight) {
                    UnviewedBadge.draw(g, x, y);
                }
            }
        }
    }

    static {
        StackCacheManager.INSTANCE.register(EMI_STACK_CACHE);
    }
}
