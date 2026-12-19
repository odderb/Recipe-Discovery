package com.odder.mixedrecipes.unlocks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Decides which tabs of a recipe viewer's screen are marked as having unviewed recipes, and marks a tab's recipes as
 * viewed once the player sees it. Keep one per open recipe screen.
 * <p>
 * The open tab keeps its mark until the player switches away. Otherwise the tab a screen opens on would lose its
 * mark before the player could notice it.
 *
 * @param <T> the viewer's tab or category type, compared with {@code equals}
 */
public final class UnviewedTabTracker<T> {
    private final Map<T, Boolean> hasUnviewed = new HashMap<>();
    private Set<ResourceLocation> checkedAgainst;

    private T visible;
    private boolean visibleWasMarked;

    /**
     * Call every frame with the tab being drawn. Use rendering rather than the viewer's "set tab" method: viewers may
     * pass through other tabs while opening or resizing, and the player never sees those.
     *
     * @param recipeIds ids of the recipes the tab shows in full, without nulls
     */
    public void onTabVisible(T tab, Supplier<Stream<ResourceLocation>> recipeIds) {
        if (!tab.equals(visible)) {
            visible = tab;
            visibleWasMarked = false;
        }

        if (!hasUnviewed(tab, recipeIds)) return;

        visibleWasMarked = true;
        var viewed = recipeIds.get().filter(ClientUnviewed::isUnviewed).toList();
        // Queued, since this invalidates item lists the viewer may be in the middle of drawing.
        Minecraft.getInstance().tell(() -> ClientUnviewed.markViewed(viewed));
    }

    public boolean isMarked(T tab, Supplier<Stream<ResourceLocation>> recipeIds) {
        return (visibleWasMarked && tab.equals(visible)) || hasUnviewed(tab, recipeIds);
    }

    private boolean hasUnviewed(T tab, Supplier<Stream<ResourceLocation>> recipeIds) {
        Set<ResourceLocation> unviewed = ClientUnviewed.recipes();
        if (unviewed.isEmpty()) return false;

        // The set is replaced on every change, so results hold for as long as it's the same one.
        if (checkedAgainst != unviewed) {
            checkedAgainst = unviewed;
            hasUnviewed.clear();
        }

        return hasUnviewed.computeIfAbsent(tab, k -> recipeIds.get().anyMatch(unviewed::contains));
    }
}
