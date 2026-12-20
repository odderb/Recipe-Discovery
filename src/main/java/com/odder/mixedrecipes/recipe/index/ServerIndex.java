package com.odder.mixedrecipes.recipe.index;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.events.RecipeUnlockIndexRebuilding;
import com.odder.mixedrecipes.recipe.manifest.ManifestLog;
import com.odder.mixedrecipes.unlocks.requirements.RecipeUnlockRequirement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.NeoForge;

import java.util.*;

/**
 * The server's source of truth for which items unlock which recipes.
 * <p>
 * Starts from the server's vanilla recipes, then merges entries uploaded by clients from their recipe viewer.
 * A client entry replaces a vanilla entry with the same id, since the viewer knows the recipe's real inputs.
 * Client uploads are merged a fixed number of entries per tick. Everything lives in memory and is rebuilt on
 * server start and on datapack reload.
 */
public class ServerIndex {
    private static final int MERGES_PER_TICK = 2000;

    private static final class Pending {
        final String label;
        final int size;
        final Iterator<RecipeEntry> entries;
        final Runnable onDone;
        final long queuedAt = System.nanoTime();
        long startedAt = -1;

        Pending(String label, List<RecipeEntry> entries, Runnable onDone) {
            this.label = label;
            this.size = entries.size();
            this.entries = entries.iterator();
            this.onDone = onDone;
        }
    }

    private final VanillaRecipeSource vanillaSource = new VanillaRecipeSource();

    private final Map<ResourceLocation, RecipeEntry> baseEntries = new HashMap<>();
    private final Map<ResourceLocation, RecipeEntry> clientEntries = new HashMap<>();

    // Derived from whichever entry is effective for each id (client over base).
    private final Map<Item, Set<ResourceLocation>> recipesByItem = new HashMap<>();
    private final Map<ResourceLocation, List<RecipeUnlockRequirement>> requirements = new HashMap<>();
    private final Set<ResourceLocation> defaultUnlocks = new HashSet<>();

    private final Deque<Pending> pending = new ArrayDeque<>();

    public void rebuildBase(MinecraftServer server) {
        long start = System.nanoTime();

        if (!pending.isEmpty()) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Discarding {} manifest(s) still waiting to merge", pending.size());
        }

        baseEntries.clear();
        clientEntries.clear();
        recipesByItem.clear();
        requirements.clear();
        defaultUnlocks.clear();
        pending.clear();

        for (RecipeEntry entry : vanillaSource.build(server.getRecipeManager(), server.registryAccess())) {
            baseEntries.put(entry.id(), entry);
            addDerived(entry);
        }

        NeoForge.EVENT_BUS.post(new RecipeUnlockIndexRebuilding(this));

        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Built server index base in {}: {} vanilla recipes, {} default unlocks", ManifestLog.since(start), baseEntries.size(), defaultUnlocks.size());
    }

    /**
     * Queue client entries for merging. {@code onDone} runs on the server thread once all of them are merged.
     *
     * @param label names this batch in logs, e.g. the manifest hash
     */
    public void enqueue(String label, Collection<RecipeEntry> entries, Runnable onDone) {
        pending.add(new Pending(label, List.copyOf(entries), onDone));
        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Queued manifest {} for merging: {} recipes ({} in queue)", label, entries.size(), pending.size());
    }

    public void tick() {
        int budget = MERGES_PER_TICK;

        while (budget > 0 && !pending.isEmpty()) {
            Pending current = pending.peek();
            if (current.startedAt == -1) {
                current.startedAt = System.nanoTime();
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Merging manifest {}: {} recipes, waited {} in queue", current.label, current.size, ManifestLog.since(current.queuedAt));
            }

            while (budget > 0 && current.entries.hasNext()) {
                merge(current.entries.next());
                budget--;
            }

            if (!current.entries.hasNext()) {
                pending.poll();
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Merged manifest {} in {} ({} since queued); index now has {} recipes, {} default unlocks",
                        current.label, ManifestLog.since(current.startedAt), ManifestLog.since(current.queuedAt), baseEntries.size() + countClientOnly(), defaultUnlocks.size());
                current.onDone.run();
            }
        }
    }

    public Collection<ResourceLocation> getRecipeLocations(Item item) {
        return recipesByItem.getOrDefault(item, Collections.emptySet());
    }

    /** Whether the server has this recipe itself, rather than only knowing it from a client's recipe viewer. */
    public boolean isServerRecipe(ResourceLocation recipeId) {
        return baseEntries.containsKey(recipeId);
    }

    public List<RecipeUnlockRequirement> getRequirements(ResourceLocation recipeId) {
        return requirements.getOrDefault(recipeId, Collections.emptyList());
    }

    public Set<ResourceLocation> getDefaultUnlocks() {
        return Collections.unmodifiableSet(defaultUnlocks);
    }

    public List<Item> getOutputs(ResourceLocation recipeId) {
        RecipeEntry entry = effective(recipeId);
        return entry == null ? List.of() : entry.outputs();
    }

    private int countClientOnly() {
        int count = 0;
        for (ResourceLocation id : clientEntries.keySet()) {
            if (!baseEntries.containsKey(id)) count++;
        }
        return count;
    }

    private RecipeEntry effective(ResourceLocation id) {
        RecipeEntry client = clientEntries.get(id);
        return client != null ? client : baseEntries.get(id);
    }

    private void merge(RecipeEntry entry) {
        RecipeEntry previous = effective(entry.id());
        if (previous != null) {
            removeDerived(previous);
        }

        clientEntries.put(entry.id(), entry);
        addDerived(entry);
    }

    private void addDerived(RecipeEntry entry) {
        entry.inputItems().forEach(item -> recipesByItem.computeIfAbsent(item, k -> new HashSet<>()).add(entry.id()));
        requirements.put(entry.id(), entry.toRequirements());
        if (entry.defaultUnlock()) {
            defaultUnlocks.add(entry.id());
        }
    }

    private void removeDerived(RecipeEntry entry) {
        entry.inputItems().forEach(item -> {
            var ids = recipesByItem.get(item);
            if (ids == null) return;
            ids.remove(entry.id());
            if (ids.isEmpty()) recipesByItem.remove(item);
        });
        requirements.remove(entry.id());
        defaultUnlocks.remove(entry.id());
    }
}
