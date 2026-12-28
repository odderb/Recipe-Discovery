package com.odder.mixedrecipes.recipe.manifest;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.JustEnoughThreads;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Client-side collector for the recipes a recipe viewer knows about. Subclasses read their viewer's data and
 * describe each recipe through {@link #addRecipe}, {@link #addRequirement}, {@link #addOutput} and {@link #addDefaultUnlock}.
 * The finished manifest is identified by a hash of its content and {@link ManifestOrigin}, and uploaded to the server
 * on request.
 */
public abstract class ClientManifest {
    public enum Status {
        EMPTY,
        BUILDING,
        READY
    }

    private static final class Draft {
        final List<List<Item>> requirements = new ArrayList<>();
        final LinkedHashSet<Item> outputs = new LinkedHashSet<>();
        final List<ItemStack> outputStacks = new ArrayList<>(1);
        boolean defaultUnlock;
    }

    private final Map<ResourceLocation, Draft> drafts = new HashMap<>();
    /** Exact outputs of each recipe. Only used to mark unviewed items on this client, so never uploaded or hashed. */
    private volatile Map<ResourceLocation, List<ItemStack>> outputStacks = Map.of();
    private Status status = Status.EMPTY;
    private List<RecipeEntry> entries = List.of();
    private long hash;
    private ManifestOrigin origin;
    private int version;
    private long buildStartTime;

    /** The recipe viewer this manifest reads. */
    protected abstract ManifestOrigin.Viewer viewer();

    /** Whether the viewer has finished loading data this manifest hasn't been built from yet. */
    protected abstract boolean isSourceChanged();

    /** Called once when a build starts, before the first {@link #tickBuild()}. */
    protected void onBuildStarted() {}

    /** Called by {@link #invalidate()}; forget what the last build was made from so the next load rebuilds. */
    protected void onInvalidated() {}

    /** Collect recipes. Return {@link Status#BUILDING} to continue next tick, {@link Status#READY} when done. */
    protected abstract Status tickBuild();

    public final void tick() {
        if (status != Status.BUILDING && isSourceChanged()) {
            drafts.clear();
            status = Status.BUILDING;
            buildStartTime = System.nanoTime();
            // Read now, as other mods' settings decide what the viewer is about to hand over.
            origin = new ManifestOrigin(viewer(), JustEnoughThreads.mergesRecipes());
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Recipe viewer data changed, building manifest ({})", getClass().getSimpleName());
            onBuildStarted();
        }

        if (status == Status.BUILDING) {
            status = tickBuild();
            if (status == Status.READY) {
                finish();
            }
        }
    }

    /** Drop the built manifest, e.g. when leaving a world, so stale recipes are never announced. */
    public void invalidate() {
        drafts.clear();
        entries = List.of();
        outputStacks = Map.of();
        hash = 0;
        status = Status.EMPTY;
        onInvalidated();
    }

    public boolean isReady() {
        return status == Status.READY;
    }

    public long hash() {
        return hash;
    }

    /** What the last build was made from. Only meaningful while {@link #isReady()}. */
    public ManifestOrigin origin() {
        return origin;
    }

    /** Increments every time a build finishes, so callers can tell when to announce again. */
    public int version() {
        return version;
    }

    public List<RecipeEntry> entries() {
        return entries;
    }

    /** What a recipe makes, including item data such as the kind of potion. Don't modify the stacks. */
    public List<ItemStack> outputStacks(ResourceLocation recipeId) {
        return outputStacks.getOrDefault(recipeId, List.of());
    }

    /** Equal for stacks the viewer lists as the same item, e.g. the same kind of potion. */
    public abstract Object variantOf(ItemStack stack);

    /** Include a recipe even if it turns out to have no item inputs or outputs, so it still gets unlocked. */
    protected void addRecipe(ResourceLocation recipeId) {
        draft(recipeId);
    }

    protected void addRequirement(ResourceLocation recipeId, Collection<Item> oneOf) {
        if (oneOf.isEmpty()) return;
        draft(recipeId).requirements.add(List.copyOf(new LinkedHashSet<>(oneOf)));
    }

    protected void addOutput(ResourceLocation recipeId, ItemStack stack) {
        if (stack.isEmpty()) return;
        Draft draft = draft(recipeId);
        draft.outputs.add(stack.getItem());
        draft.outputStacks.add(stack);
    }

    protected void addDefaultUnlock(ResourceLocation recipeId) {
        draft(recipeId).defaultUnlock = true;
    }

    private Draft draft(ResourceLocation recipeId) {
        return drafts.computeIfAbsent(recipeId, k -> new Draft());
    }

    private void finish() {
        // Replaced before the entries, which is what readers watch to notice a new build.
        Map<ResourceLocation, List<ItemStack>> stacks = new HashMap<>();
        drafts.forEach((id, draft) -> stacks.put(id, draft.outputStacks));
        outputStacks = stacks;

        entries = drafts.entrySet().stream()
                // A recipe with no item inputs can never be unlocked by finding items, so everyone gets it.
                .map(e -> new RecipeEntry(e.getKey(), List.copyOf(e.getValue().requirements), List.copyOf(e.getValue().outputs),
                        e.getValue().defaultUnlock || e.getValue().requirements.isEmpty()))
                .sorted(Comparator.comparing(RecipeEntry::id))
                .toList();
        drafts.clear();
        hash = computeHash(origin, entries);
        version++;

        long defaults = entries.stream().filter(RecipeEntry::defaultUnlock).count();
        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Built manifest {} ({}) in {}: {} recipes ({} default unlocks)", ManifestLog.hash(hash), origin, ManifestLog.since(buildStartTime), entries.size(), defaults);
    }

    /**
     * Stable across sessions and registry id assignments: hashes ids and item registry names, with item sets sorted.
     * The origin is included because the server treats entries differently depending on it, so the same recipes from
     * a different origin are a different manifest.
     */
    private static long computeHash(ManifestOrigin origin, List<RecipeEntry> entries) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }

        update(digest, origin.viewer().name());
        update(digest, origin.merged() ? "M" : "-");

        for (RecipeEntry entry : entries) {
            update(digest, entry.id().toString());
            for (List<Item> oneOf : entry.requirements()) {
                update(digest, "[");
                sortedKeys(oneOf).forEach(key -> update(digest, key));
            }
            update(digest, "->");
            sortedKeys(entry.outputs()).forEach(key -> update(digest, key));
            update(digest, entry.defaultUnlock() ? "D" : "-");
        }

        return ByteBuffer.wrap(digest.digest()).getLong();
    }

    private static List<String> sortedKeys(List<Item> items) {
        return items.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).sorted().toList();
    }

    private static void update(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }
}
