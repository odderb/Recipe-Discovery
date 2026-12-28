package com.odder.mixedrecipes.unlocks;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.packet.ManifestStatusPacket;
import com.odder.mixedrecipes.packet.RequestManifestPacket;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import com.odder.mixedrecipes.recipe.index.ServerIndex;
import com.odder.mixedrecipes.recipe.manifest.ManifestLog;
import com.odder.mixedrecipes.recipe.manifest.ManifestOrigin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Server side of manifest uploads. Clients announce their manifest hash; the first client with an unknown hash is
 * asked to upload it, and anyone else announcing the same hash waits. If the uploader leaves or switches to a
 * different manifest mid-upload, the next waiting client is asked instead. Completed uploads are queued into the
 * {@link ServerIndex}, which merges them over several ticks. Clients are told the outcome for logging.
 */
public class ManifestSync {
    private static final int MAX_CHUNKS = 10_000;

    private static final class Transfer {
        final long hash;
        // Part of the hash, so everyone announcing this hash sent the same origin.
        final ManifestOrigin origin;
        ServerPlayer uploader;
        long requestedAt;
        long firstChunkAt = -1;
        int total = -1;
        final Map<Integer, List<RecipeEntry>> chunks = new HashMap<>();
        final LinkedHashSet<ServerPlayer> waiting = new LinkedHashSet<>();

        Transfer(long hash, ManifestOrigin origin) {
            this.hash = hash;
            this.origin = origin;
        }
    }

    private final ServerIndex index;
    private final Consumer<Long> onMerged;
    private final Consumer<ServerPlayer> onAlreadyKnown;

    /** Hashes whose upload finished and are queued in or merged into the index. */
    private final Set<Long> receivedHashes = new HashSet<>();
    /** Subset of {@link #receivedHashes} that is fully merged. */
    private final Set<Long> mergedHashes = new HashSet<>();
    /** The recipes in each received manifest. */
    private final Map<Long, Set<ResourceLocation>> recipesByHash = new HashMap<>();
    private final Map<Long, Transfer> transfers = new HashMap<>();
    /** The hash each player last announced, so they can be told when it merges. */
    private final Map<ServerPlayer, Long> announced = new HashMap<>();

    /**
     * @param onMerged       runs on the server thread once an uploaded manifest is fully merged into the index
     * @param onAlreadyKnown runs when a player announces a manifest that was merged before
     */
    public ManifestSync(ServerIndex index, Consumer<Long> onMerged, Consumer<ServerPlayer> onAlreadyKnown) {
        this.index = index;
        this.onMerged = onMerged;
        this.onAlreadyKnown = onAlreadyKnown;
    }

    /**
     * Whether the player can look this recipe up. The index combines the recipes of everyone's viewers, and those can
     * have different ids for the same recipe. Without a viewer, or until its manifest is merged, only the server's own
     * recipes count.
     */
    public boolean isVisibleTo(ServerPlayer player, ResourceLocation recipeId) {
        Long hash = announced.get(player);
        return hash != null && mergedHashes.contains(hash)
                ? recipesByHash.get(hash).contains(recipeId)
                : index.isServerRecipe(recipeId);
    }

    /** Forget every manifest. Call whenever the index is rebuilt; clients re-announce after their viewer reloads. */
    public void reset(String reason) {
        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Resetting manifest state ({}): forgetting {} manifest(s), cancelling {} upload(s)",
                reason, receivedHashes.size(), transfers.size());
        receivedHashes.clear();
        mergedHashes.clear();
        recipesByHash.clear();
        transfers.clear();
        announced.clear();
    }

    public void onHash(ServerPlayer player, long hash, ManifestOrigin origin) {
        String name = name(player);
        announced.put(player, hash);

        // A player who was uploading or waiting on a different manifest has moved on from it.
        for (Transfer transfer : List.copyOf(transfers.values())) {
            transfer.waiting.remove(player);
            if (transfer.uploader == player && transfer.hash != hash) {
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} switched from manifest {} to {} mid-upload", name, ManifestLog.hash(transfer.hash), ManifestLog.hash(hash));
                reassign(transfer);
            }
        }

        if (mergedHashes.contains(hash)) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} announced manifest {}: already merged, no upload needed", name, ManifestLog.hash(hash));
            onAlreadyKnown.accept(player);
            status(player, hash, ManifestStatusPacket.Status.ALREADY_KNOWN);
            return;
        }

        if (receivedHashes.contains(hash)) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} announced manifest {}: already received, still merging", name, ManifestLog.hash(hash));
            status(player, hash, ManifestStatusPacket.Status.WAITING);
            return;
        }

        Transfer existing = transfers.get(hash);
        if (existing != null) {
            if (existing.uploader != player) {
                existing.waiting.add(player);
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} announced manifest {}: {} is already uploading it, waiting ({} waiting)",
                        name, ManifestLog.hash(hash), name(existing.uploader), existing.waiting.size());
                status(player, hash, ManifestStatusPacket.Status.WAITING);
            }
            return;
        }

        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} announced new manifest {} ({}): requesting upload", name, ManifestLog.hash(hash), origin);
        Transfer transfer = new Transfer(hash, origin);
        transfers.put(hash, transfer);
        request(transfer, player);
    }

    public void onChunk(ServerPlayer player, long hash, int index, int total, List<RecipeEntry> entries) {
        Transfer transfer = transfers.get(hash);
        if (transfer == null || transfer.uploader != player) {
            MixedRecipes.LOGGER.debug(ManifestLog.PREFIX + "Ignoring chunk {} of manifest {} from {}: not the active uploader", index, ManifestLog.hash(hash), name(player));
            return;
        }

        if (total <= 0 || total > MAX_CHUNKS || index < 0 || index >= total || (transfer.total != -1 && transfer.total != total)) {
            MixedRecipes.LOGGER.warn(ManifestLog.PREFIX + "Discarding malformed chunk of manifest {} from {} [index={}, total={}]", ManifestLog.hash(hash), name(player), index, total);
            return;
        }

        if (transfer.firstChunkAt == -1) {
            transfer.firstChunkAt = System.nanoTime();
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Receiving manifest {} from {}: {} chunk(s), first arrived {} after request",
                    ManifestLog.hash(hash), name(player), total, ManifestLog.since(transfer.requestedAt));
        }

        transfer.total = total;
        transfer.chunks.put(index, entries);
        MixedRecipes.LOGGER.debug(ManifestLog.PREFIX + "Manifest {} chunk {}/{} ({} recipes)", ManifestLog.hash(hash), transfer.chunks.size(), total, entries.size());

        if (transfer.chunks.size() == total) {
            complete(transfer);
        }
    }

    public void onLogout(ServerPlayer player) {
        announced.remove(player);
        for (Transfer transfer : List.copyOf(transfers.values())) {
            transfer.waiting.remove(player);
            if (transfer.uploader == player) {
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "{} disconnected while uploading manifest {} ({}/{} chunks received)",
                        name(player), ManifestLog.hash(transfer.hash), transfer.chunks.size(), transfer.total == -1 ? "?" : transfer.total);
                reassign(transfer);
            }
        }
    }

    private void complete(Transfer transfer) {
        transfers.remove(transfer.hash);
        receivedHashes.add(transfer.hash);

        List<RecipeEntry> entries = new ArrayList<>();
        for (int i = 0; i < transfer.total; i++) {
            entries.addAll(transfer.chunks.get(i));
        }

        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Received manifest {} from {}: {} recipes in {} chunk(s), transfer took {} ({} since request)",
                ManifestLog.hash(transfer.hash), name(transfer.uploader), entries.size(), transfer.total,
                ManifestLog.since(transfer.firstChunkAt), ManifestLog.since(transfer.requestedAt));

        long hash = transfer.hash;
        recipesByHash.put(hash, entries.stream().map(RecipeEntry::id).collect(Collectors.toSet()));
        index.enqueue(ManifestLog.hash(hash), entries, transfer.origin.merged(), () -> {
            mergedHashes.add(hash);
            onMerged.accept(hash);
            announced.forEach((player, playerHash) -> {
                if (playerHash == hash) status(player, hash, ManifestStatusPacket.Status.MERGED);
            });
        });
    }

    private void reassign(Transfer transfer) {
        Iterator<ServerPlayer> next = transfer.waiting.iterator();
        if (!next.hasNext()) {
            transfers.remove(transfer.hash);
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Dropped upload of manifest {}: no other player has it", ManifestLog.hash(transfer.hash));
            return;
        }

        ServerPlayer uploader = next.next();
        next.remove();
        transfer.total = -1;
        transfer.firstChunkAt = -1;
        transfer.chunks.clear();
        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Asking {} to upload manifest {} instead", name(uploader), ManifestLog.hash(transfer.hash));
        request(transfer, uploader);
    }

    private static void request(Transfer transfer, ServerPlayer player) {
        transfer.uploader = player;
        transfer.requestedAt = System.nanoTime();
        PacketDistributor.sendToPlayer(player, new RequestManifestPacket(transfer.hash));
    }

    private static void status(ServerPlayer player, long hash, ManifestStatusPacket.Status status) {
        PacketDistributor.sendToPlayer(player, new ManifestStatusPacket(hash, status));
    }

    private static String name(ServerPlayer player) {
        return player.getGameProfile().getName();
    }
}
