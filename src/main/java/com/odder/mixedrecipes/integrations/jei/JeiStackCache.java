package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.integrations.StackCache;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.ItemVisibility;
import com.odder.mixedrecipes.unlocks.client.UnviewedItems;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.gui.overlay.elements.IElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Filters and sorts the lists JEI shows next to inventories. One instance outlives all of JEI's restarts; JEI's grids
 * compare {@link #revision()} to know when to lay themselves out again.
 */
public final class JeiStackCache implements StackCache {
    public static final JeiStackCache INSTANCE = new JeiStackCache();

    private int revision;
    private boolean busy;

    private ItemVisibility.Filter visibility;
    private Set<?> visibilitySeen;

    private List<IElement<?>> lastProvided;
    private List<IElement<?>> itemList;

    private JeiStackCache() {}

    @Override
    public void markDirty() {
        ItemVisibility.markDirty();
        reset();
        busy = true;
    }

    @Override
    public boolean isBusy() {
        return busy;
    }

    /** Changes whenever lists returned earlier are outdated. */
    public int revision() {
        LocalPlayer player = Minecraft.getInstance().player;
        // Items can be seen without unlocking anything, which nothing else reports. The set is replaced on every sync.
        if (player != null && visibility != null && player.getData(Attachments.SEEN_ITEMS) != visibilitySeen) {
            reset();
        }
        return revision;
    }

    /** JEI's item list without locked items, and with unviewed ones first. */
    public List<IElement<?>> itemList(List<IElement<?>> provided) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!JeiIntegration.isActive() || player == null) return provided;

        revision();
        // JEI caches its list too and only replaces it when the contents change.
        if (itemList == null || lastProvided != provided) {
            lastProvided = provided;
            itemList = player.isCreative() ? provided : unviewedFirst(visible(player, provided));
        }
        busy = false;
        return itemList;
    }

    /** Bookmarks or lookup history without locked items. The player arranged these, so the order is kept. */
    public List<IElement<?>> sideList(List<IElement<?>> provided) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!JeiIntegration.isActive() || player == null || provided.isEmpty()) return provided;

        revision();
        return visible(player, provided);
    }

    public static boolean isUnviewed(IElement<?> element, UnviewedItems unviewed) {
        return element.getTypedIngredient().getItemStack().filter(unviewed::contains).isPresent();
    }

    private void reset() {
        revision++;
        visibility = null;
        visibilitySeen = null;
        lastProvided = null;
        itemList = null;
    }

    private List<IElement<?>> visible(LocalPlayer player, List<IElement<?>> elements) {
        if (visibility == null) {
            visibilitySeen = player.getData(Attachments.SEEN_ITEMS);
            visibility = ItemVisibility.snapshot(player);
        }
        if (!visibility.hidesLocked()) return elements;
        return elements.stream().filter(element -> isVisible(element.getTypedIngredient())).toList();
    }

    private <T> boolean isVisible(ITypedIngredient<T> ingredient) {
        List<Item> items = ingredient.getItemStack().map(stack -> List.of(stack.getItem())).orElse(List.of());
        ResourceLocation id = JeiIntegration.runtime()
                .map(runtime -> runtime.getIngredientManager().getIngredientHelper(ingredient.getType()).getResourceLocation(ingredient.getIngredient()))
                .orElse(null);
        return id == null || visibility.isVisible(items, List.of(id));
    }

    private static List<IElement<?>> unviewedFirst(List<IElement<?>> elements) {
        UnviewedItems unviewed = ClientUnviewed.items();
        if (unviewed.isEmpty()) return elements;
        return elements.stream()
                .sorted(Comparator.comparingInt(element -> isUnviewed(element, unviewed) ? 0 : 1))
                .toList();
    }
}
