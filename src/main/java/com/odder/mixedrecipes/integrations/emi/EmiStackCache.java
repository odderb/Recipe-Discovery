package com.odder.mixedrecipes.integrations.emi;

import com.evandev.remi.feature.stackgroup.EmiGroupStack;
import com.evandev.remi.feature.stackgroup.data.EmiStackGroup;
import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.IntegrationFlags;
import com.odder.mixedrecipes.integrations.StackCache;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.ItemVisibility;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.runtime.EmiSidebars;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.*;
import java.util.stream.Collectors;

public class EmiStackCache implements StackCache {
    private final HashMap<SidebarType, List<? extends EmiIngredient>> cache = new HashMap<>();
    private final HashMap<SidebarType, Boolean> dirty = new HashMap<>();
    private final HashMap<SidebarType, List<? extends EmiIngredient>> lastProvided = new HashMap<>();

    @Override
    public boolean isBusy() {
        return !dirty.isEmpty();
    }

    public void updateLastEmiProvided(SidebarType type, List<? extends EmiIngredient> original) {
        var current = lastProvided.getOrDefault(type, null);

        if (current != original) {
            lastProvided.put(type, original);
            markDirty(type);
        }
    }

    public void markDirty(SidebarType sidebarType) {
        if (dirty.getOrDefault(sidebarType, false)) return;

        ItemVisibility.markDirty();
        dirty.put(sidebarType, true);
        var sidebar = EmiScreenManager.getPanelFor(sidebarType);
        if (sidebar != null) {
            sidebar.getSpaces().forEach(space -> space.batcher.repopulate());
        }
        MixedRecipes.LOGGER.debug("EMI sidebar {} was marked dirty", sidebarType);
    }

    public void markDirty() {
        for(SidebarType sidebarType : SidebarType.values()) {
            markDirty(sidebarType);
        }
        ItemVisibility.markDirty();
    }

    public Optional<List<? extends EmiIngredient>> getStacks(SidebarType sidebarType) {
        if (dirty.getOrDefault(sidebarType, false)) {
            dirty.remove(sidebarType);
            createCache(sidebarType);
        }

        if (cache.containsKey(sidebarType)) {
            return Optional.of(cache.get(sidebarType));
        }

        return Optional.empty();
    }

    private void createCache(SidebarType sidebarType) {
        List<? extends EmiIngredient> original = lastProvided.getOrDefault(sidebarType, EmiSidebars.getStacks(sidebarType));

        var player = Minecraft.getInstance().player;

        if (player.isCreative()) {
            cache.put(sidebarType, original);
            return;
        }

        ItemVisibility.Filter visibility = ItemVisibility.snapshot(player);

        var data = ClientUnviewed.items()
                .stream()
                .map(ItemStack::new)
                .map(Ingredient::of)
                .map(EmiIngredient::of)
                .collect(Collectors.toSet());

        HashSet<EmiIngredient> groupIngredients = new HashSet<>();

        var sorted = original.stream()
                .filter(ingredient -> {
                    if (!visibility.hidesLocked()) return true;

                    List<EmiStack> stacks = ingredient.getEmiStacks();

                    if (IntegrationFlags.REMI) {
                        if (ingredient instanceof EmiGroupStack group) {
                            stacks = group.getItems().stream().flatMap(item -> item.getEmiStacks().stream()).toList();
                        }
                    }

                    List<Item> represented = stacks.stream().map(stack -> stack.getItemStack().getItem()).toList();
                    List<ResourceLocation> outputIds = ingredient.getEmiStacks().stream().map(EmiStack::getId).toList();

                    return visibility.isVisible(represented, outputIds);
                })
                .peek(ingredient -> {
                    if (IntegrationFlags.REMI) {
                        if (ingredient instanceof EmiGroupStack group) {
                            groupIngredients.addAll(group.getItems().stream().flatMap(item -> item.getEmiStacks().stream()).toList());
                        }
                    }
                })
                .sorted(Comparator.comparingInt(i -> data.contains(i) && !groupIngredients.contains(i) ? 0 : 1))
                .toList();

        cache.put(sidebarType, sorted);

        MixedRecipes.LOGGER.debug("Recent unlocks rebuilt for sidebar {}", sidebarType);
    }
}
