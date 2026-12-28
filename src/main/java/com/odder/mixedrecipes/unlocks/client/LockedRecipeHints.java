package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.Config;
import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.attachment.Attachments;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Backend-agnostic text, textures and reveal rules for a locked recipe's placeholder display.
 */
public final class LockedRecipeHints {
    public static final ResourceLocation MISSING_ITEM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "textures/gui/question-mark.png");

    private LockedRecipeHints() {}

    public static Component lockedLabel() {
        return Component.translatable("mixedrecipe.locked");
    }

    /**
     * The locked label with how many of the recipe's distinct inputs the player has discovered, when the server lets
     * locked recipes reveal seen inputs.
     */
    public static Component lockedLabel(int discovered, int total) {
        if (total == 0 || !Config.revealSeenInputs()) return lockedLabel();
        return Component.translatable("mixedrecipe.locked.progress", discovered, total);
    }

    /** The recipe's output names joined into one line, used as the placeholder title. */
    public static MutableComponent outputsText(Stream<Component> outputNames) {
        MutableComponent text = Component.empty();
        outputNames.forEach(text::append);
        return text;
    }

    /** Whether an input stack may be revealed: the player has seen that item, and the server allows revealing inputs. */
    public static Predicate<ItemStack> revealPredicate(Player player) {
        if (!Config.revealSeenInputs()) return stack -> false;
        var seen = player.getData(Attachments.SEEN_ITEMS);
        return stack -> seen.contains(stack.getItemHolder());
    }
}
