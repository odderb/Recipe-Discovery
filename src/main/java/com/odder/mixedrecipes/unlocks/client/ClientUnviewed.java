package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.MixedRecipesClient;
import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.integrations.StackCacheManager;
import com.odder.mixedrecipes.packet.MarkViewedPacket;
import com.odder.mixedrecipes.recipe.RecipeUtilities;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Backend-agnostic view of the recipes the local player has unlocked but not looked at yet.
 * Only recipe ids are stored; which items to highlight is derived from those recipes' outputs.
 */
public final class ClientUnviewed {
    /**
     * Items derived from one particular state. The unviewed set and manifest entries are replaced rather than
     * modified when they change, so comparing identity is enough to know whether this is still current.
     */
    private record Derived(Set<ResourceLocation> recipes, List<RecipeEntry> entries, UnviewedItems items) {}

    // Recipe viewers may read this from their reload threads.
    private static volatile Derived derived;

    private ClientUnviewed() {}

    /** Ids of all unviewed recipes. Don't modify; a new set is created on every change. */
    public static Set<ResourceLocation> recipes() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? Set.of() : player.getData(Attachments.UNVIEWED_RECIPES);
    }

    public static boolean isUnviewed(ResourceLocation recipeId) {
        return recipes().contains(recipeId);
    }

    /**
     * Every item produced by an unviewed recipe. With a recipe viewer this is empty until its manifest is built, and
     * leaves out recipes the viewer doesn't have, since the player would have no way to view those.
     */
    public static UnviewedItems items() {
        LocalPlayer player = Minecraft.getInstance().player;
        Set<ResourceLocation> recipes = recipes();
        if (player == null || recipes.isEmpty()) return UnviewedItems.EMPTY;

        // Null without a recipe viewer.
        ClientManifest manifest = MixedRecipesClient.manifestSync.manifest().orElse(null);
        List<RecipeEntry> entries = manifest == null ? null : manifest.entries();

        Derived current = derived;
        if (current != null && current.recipes == recipes && current.entries == entries) {
            return current.items;
        }

        List<ItemStack> outputs = new ArrayList<>();
        if (manifest != null) {
            for (RecipeEntry entry : entries) {
                if (recipes.contains(entry.id())) {
                    outputs.addAll(manifest.outputStacks(entry.id()));
                }
            }
        } else {
            for (var recipe : RecipeUtilities.getRecipes(player.connection.getRecipeManager(), recipes)) {
                outputs.add(recipe.value().getResultItem(player.registryAccess()));
            }
        }

        UnviewedItems result = new UnviewedItems(outputs, manifest == null ? ItemStack::getItem : manifest::variantOf);
        derived = new Derived(recipes, entries, result);
        return result;
    }

    /** Forget the derived items, for changes identity can't reveal (the client's recipe manager being refilled). */
    static void invalidate() {
        derived = null;
    }

    /** Mark recipes as viewed, locally right away and on the server. Ids that aren't unviewed are ignored. */
    public static void markViewed(Collection<ResourceLocation> recipeIds) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        var remaining = new HashSet<>(recipes());
        List<ResourceLocation> viewed = recipeIds.stream().filter(remaining::remove).toList();
        if (viewed.isEmpty()) return;

        sendViewed(viewed);

        // reflect it locally before server syncs
        player.setData(Attachments.UNVIEWED_RECIPES, remaining);
        StackCacheManager.INSTANCE.notifyChanged();
    }

    private static void sendViewed(List<ResourceLocation> viewed) {
        List<ResourceLocation> batch = new ArrayList<>();
        int bytes = 0;

        for (ResourceLocation id : viewed) {
            int size = MarkViewedPacket.estimatedSize(id);
            if (!batch.isEmpty() && bytes + size > MarkViewedPacket.MAX_BYTES) {
                PacketDistributor.sendToServer(new MarkViewedPacket(batch));
                batch = new ArrayList<>();
                bytes = 0;
            }
            batch.add(id);
            bytes += size;
        }

        PacketDistributor.sendToServer(new MarkViewedPacket(batch));
    }
}
