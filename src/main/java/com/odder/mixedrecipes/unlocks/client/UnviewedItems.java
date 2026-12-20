package com.odder.mixedrecipes.unlocks.client;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * The items made by unviewed recipes, told apart the way the recipe viewer does it: a potion only matches the same
 * potion, while most items match whatever their data is.
 */
public final class UnviewedItems {
    static final UnviewedItems EMPTY = new UnviewedItems(List.of(), ItemStack::getItem);

    private final List<ItemStack> stacks = new ArrayList<>();
    private final Set<Item> items = new HashSet<>();
    private final Set<Object> variants = new HashSet<>();
    private final Function<ItemStack, Object> variantOf;

    /** @param variantOf returns equal objects for stacks that count as the same item */
    public UnviewedItems(Collection<ItemStack> outputs, Function<ItemStack, Object> variantOf) {
        this.variantOf = variantOf;
        for (ItemStack output : outputs) {
            if (!output.isEmpty() && variants.add(variantOf.apply(output))) {
                items.add(output.getItem());
                stacks.add(output.copyWithCount(1));
            }
        }
    }

    public boolean isEmpty() {
        return stacks.isEmpty();
    }

    public boolean contains(ItemStack stack) {
        // Called for every visible item each frame, so skip working out the variant of items that can't match.
        return items.contains(stack.getItem()) && variants.contains(variantOf.apply(stack));
    }

    /** One stack of each distinct item. Don't modify. */
    public List<ItemStack> stacks() {
        return stacks;
    }
}
