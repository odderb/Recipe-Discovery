package com.odder.mixedrecipes.integrations.emi;

import com.odder.mixedrecipes.unlocks.client.LockedRecipeHints;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

public class LockedRecipe implements EmiRecipe {
    private static final int TEXT_COLOR = 0xFFFFFF;
    private static final Font FONT = Minecraft.getInstance().font;

    private final EmiRecipe delegate;

    public LockedRecipe(EmiRecipe delegate) {
        this.delegate = delegate;
    }

    private static <T> Predicate<T> distinctByKey(Function<? super T, ?> keyExtractor) {
        Map<Object, Boolean> seen = new ConcurrentHashMap<>();
        return t -> seen.putIfAbsent(keyExtractor.apply(t), Boolean.TRUE) == null;
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return delegate.getCategory();
    }

    @Override
    public ResourceLocation getId() {
        return delegate.getId();
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return delegate.getInputs().stream().filter(input -> !input.isEmpty()).toList();
    }

    @Override
    public List<EmiStack> getOutputs() {
        return delegate.getOutputs();
    }

    @Override
    public List<EmiIngredient> getCatalysts() {
        return delegate.getCatalysts();
    }

    @Override
    public int getDisplayWidth() {
        String str = getLockedText().getString();
        String itemText = getItemText().getString();

        return Math.max(FONT.width(itemText), Math.max(delegate.getDisplayWidth(), FONT.width(str)));
    }

    @Override
    public int getDisplayHeight() {
        var txt = getItemText();
        int fontHeight = FONT.lineHeight;
        int totalHeight = (txt.getSiblings().size())*fontHeight;
        totalHeight += fontHeight;
        return totalHeight+18+4;
    }

    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        int displayWidth = getDisplayWidth();
        int heightOffset = 0;

        var itemsTxt = widgets.addText(
                getItemText(),
                displayWidth / 2, heightOffset,
                TEXT_COLOR,
                true
        ).horizontalAlign(TextWidget.Alignment.CENTER);

        heightOffset += itemsTxt.getBounds().height()+2;

        var lockedTxt = widgets.addText(
                getLockedText(),
                displayWidth / 2, heightOffset,
                TEXT_COLOR,
                true
        ).horizontalAlign(TextWidget.Alignment.CENTER);

        heightOffset += lockedTxt.getBounds().height()+2;

        var inputs = getInputs().stream().distinct().toList();
        Predicate<ItemStack> isRevealed = LockedRecipeHints.revealPredicate(Minecraft.getInstance().player);
        int slotOffset = 0;
        for (int i = 0; i < inputs.size(); i++) {
            var input = inputs.get(i);
            boolean shouldRenderItem = input.getEmiStacks().stream().anyMatch(stack -> isRevealed.test(stack.getItemStack()));
            int slotXOffset = slotOffset + (displayWidth/2) - ((inputs.size()*16)/2);
            SlotWidget slot;
            if (shouldRenderItem) {
                slot = widgets.addSlot(input, slotXOffset, heightOffset);
            } else {
                slot = widgets.addSlot(slotXOffset, heightOffset);
                widgets.addTexture(LockedRecipeHints.MISSING_ITEM_TEXTURE, slotXOffset, heightOffset, 16, 16, 0, 0, 16, 16, 16, 16);
            }

            if (slot != null)
                slotOffset += slot.getBounds().width();
        }
    }

    private Component getLockedText() {
        Predicate<ItemStack> isRevealed = LockedRecipeHints.revealPredicate(Minecraft.getInstance().player);
        var inputs = getInputs().stream().distinct().toList();
        long discovered = inputs.stream()
                .filter(input -> input.getEmiStacks().stream().anyMatch(stack -> isRevealed.test(stack.getItemStack())))
                .count();
        return LockedRecipeHints.lockedLabel((int) discovered, inputs.size());
    }

    private Component getItemText() {
        return LockedRecipeHints.outputsText(getOutputs().stream().map(EmiStack::getName));
    }
}