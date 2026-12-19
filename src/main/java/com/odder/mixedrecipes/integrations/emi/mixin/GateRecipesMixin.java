package com.odder.mixedrecipes.integrations.emi.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.odder.mixedrecipes.integrations.emi.LockedRecipe;
import com.odder.mixedrecipes.unlocks.client.RecipeGate;
import dev.emi.emi.api.recipe.EmiRecipe;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

@Mixin(targets = "dev.emi.emi.registry.EmiRecipes$Manager", remap = false)
public class GateRecipesMixin {
    @ModifyReturnValue(method = "getRecipes(Ldev/emi/emi/api/recipe/EmiRecipeCategory;)Ljava/util/List;", at = @At("RETURN"))
    private List<EmiRecipe> mixedrecipes$gateRecipeCategory(List<EmiRecipe> original) {
        return mixedrecipes$filterToKnown(original);
    }

    @ModifyReturnValue(method = "getRecipesByOutput", at = @At("RETURN"))
    private List<EmiRecipe> mixedrecipes$gateRecipes(List<EmiRecipe> original) {
        return mixedrecipes$filterToKnown(original);
    }

    @ModifyReturnValue(method = "getRecipesByInput", at = @At("RETURN"))
    private List<EmiRecipe> mixedrecipes$getRecipesByInput(List<EmiRecipe> original) {
        return mixedrecipes$filterToKnown(original);
    }

    @ModifyReturnValue(method = "getRecipe", at = @At("RETURN"))
    private EmiRecipe getRecipe(EmiRecipe original) {
        if (original == null) return null;
        return mixedrecipes$filterToKnown(List.of(original)).getFirst();
    }

    @Unique private List<EmiRecipe> mixedrecipes$filterToKnown(List<EmiRecipe> provided) {
        Predicate<ResourceLocation> isUnlocked = RecipeGate.current();

        return provided.stream()
                .map(r -> isUnlocked.test(r.getId()) ? r : new LockedRecipe(r))
                .toList();
    }
}