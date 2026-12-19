package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.Config;
import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.integrations.OutputItemsStackCache;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Backend-agnostic rule for whether an item list entry is shown when {@code hide_locked_recipes} is enabled.
 */
public final class ItemVisibility {
    private static final OutputItemsStackCache OUTPUT_ITEMS = new OutputItemsStackCache();

    private ItemVisibility() {}

    /** Rebuild the set of items the player can currently craft. */
    public static void markDirty() {
        OUTPUT_ITEMS.markDirty();
    }

    /** Snapshot of the player's seen items and the current config. Take one per list rebuild. */
    public static Filter snapshot(Player player) {
        Set<Item> seen = player.getData(Attachments.SEEN_ITEMS)
                .stream()
                .map(Holder::value)
                .collect(Collectors.toSet());

        boolean hideLocked = Config.HIDE_LOCKED_RECIPES.get() && !player.isCreative();
        return new Filter(seen, hideLocked);
    }

    public static final class Filter {
        private final Set<Item> seen;
        private final boolean hideLocked;

        private Filter(Set<Item> seen, boolean hideLocked) {
            this.seen = seen;
            this.hideLocked = hideLocked;
        }

        public boolean hidesLocked() {
            return hideLocked;
        }

        /**
         * An entry is visible if the player has seen any item it represents,
         * or if every output id it stands for is craftable from an unlocked recipe.
         *
         * @param representedItems items checked against the player's seen items (for groups, all members)
         * @param outputIds        ids checked against unlocked recipe outputs
         */
        public boolean isVisible(Collection<Item> representedItems, Collection<ResourceLocation> outputIds) {
            if (!hideLocked) return true;

            if (representedItems.stream().anyMatch(seen::contains)) return true;

            return outputIds.stream().allMatch(OUTPUT_ITEMS::isUnlocked);
        }
    }
}
