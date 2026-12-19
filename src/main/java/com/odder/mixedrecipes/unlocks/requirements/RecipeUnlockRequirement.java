package com.odder.mixedrecipes.unlocks.requirements;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import java.util.Set;

public interface RecipeUnlockRequirement {
    boolean check(ServerPlayer player);

    /** Same as {@link #check(ServerPlayer)}, using an already-computed set of the player's seen items. */
    default boolean check(ServerPlayer player, Set<Item> seen) {
        return check(player);
    }
}
