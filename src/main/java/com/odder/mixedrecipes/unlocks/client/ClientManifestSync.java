package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.MixedRecipesClient;
import com.odder.mixedrecipes.integrations.Backends;
import com.odder.mixedrecipes.packet.ManifestChunkPacket;
import com.odder.mixedrecipes.packet.ManifestHashPacket;
import com.odder.mixedrecipes.packet.ManifestStatusPacket;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;
import com.odder.mixedrecipes.recipe.manifest.ManifestLog;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Client side of manifest uploads. Builds the active backend's manifest whenever its viewer reloads, announces the
 * manifest's hash to the server, and uploads it in chunks spread across ticks when the server asks.
 */
public class ClientManifestSync {
    private static final int CHUNKS_PER_TICK = 4;

    private static final class Upload {
        final long hash;
        final List<List<RecipeEntry>> chunks;
        final long startedAt = System.nanoTime();
        int nextChunk;

        Upload(long hash, List<List<RecipeEntry>> chunks) {
            this.hash = hash;
            this.chunks = chunks;
        }
    }

    private Optional<ClientManifest> manifest;
    private int announcedVersion = -1;
    private long announcedHash;
    private long announcedAt;
    private long loggedInAt;
    private boolean exchangeComplete;
    private Upload upload;

    @SubscribeEvent
    private void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn ev) {
        // New connection: the server knows nothing about us yet.
        announcedVersion = -1;
        exchangeComplete = false;
        upload = null;
        loggedInAt = System.nanoTime();
    }

    @SubscribeEvent
    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut ev) {
        if (upload != null) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Disconnected mid-upload of manifest {} ({}/{} chunks sent)",
                    ManifestLog.hash(upload.hash), upload.nextChunk, upload.chunks.size());
        }

        announcedVersion = -1;
        exchangeComplete = false;
        upload = null;
        // The next world may have different recipes; rebuild once the viewer reloads there.
        if (manifest != null && manifest.isPresent()) {
            manifest.get().invalidate();
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Cleared manifest on disconnect");
        }
    }

    @SubscribeEvent
    private void onClientTick(ClientTickEvent.Post ev) {
        if (manifest().isEmpty()) return;

        // Only build while connected, so the viewer data belongs to the current world.
        if (Minecraft.getInstance().getConnection() == null) return;

        ClientManifest current = manifest.get();
        current.tick();

        if (current.isReady() && announcedVersion != current.version()) {
            if (upload != null) {
                MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Manifest rebuilt, abandoning upload of {} ({}/{} chunks sent)",
                        ManifestLog.hash(upload.hash), upload.nextChunk, upload.chunks.size());
                upload = null;
            }

            announcedVersion = current.version();
            exchangeComplete = false;
            announcedHash = current.hash();
            announcedAt = System.nanoTime();
            PacketDistributor.sendToServer(new ManifestHashPacket(current.hash(), current.origin()));
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Announced manifest {} ({} recipes, {}) to server, {} after joining",
                    ManifestLog.hash(current.hash()), current.entries().size(), current.origin(), ManifestLog.since(loggedInAt));

            // Unviewed items are derived from the manifest's outputs.
            MixedRecipesClient.unlocks.refreshViews();
        }

        sendChunks();
    }

    public void onUploadRequested(long hash) {
        if (manifest == null || manifest.isEmpty()) return;

        ClientManifest current = manifest.get();
        if (!current.isReady() || current.hash() != hash) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Ignoring request for outdated manifest {}", ManifestLog.hash(hash));
            return;
        }

        upload = new Upload(hash, chunk(current.entries()));
        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Server requested manifest {} ({} after announcing): uploading {} recipes in {} chunk(s)",
                ManifestLog.hash(hash), ManifestLog.since(announcedAt), current.entries().size(), upload.chunks.size());
    }

    /** The active recipe viewer's manifest, or empty without a viewer. Has no entries until it is built. */
    public Optional<ClientManifest> manifest() {
        // Created lazily so integration flags are set by the time the backend is chosen.
        if (manifest == null) {
            manifest = Backends.createManifest();
        }
        return manifest;
    }

    /** Whether a recipe viewer backend is active and producing manifests. */
    public boolean hasManifest() {
        return manifest != null && manifest.isPresent();
    }

    /** Whether the server has confirmed it has the manifest this client last announced. */
    public boolean isExchangeComplete() {
        return exchangeComplete;
    }

    public void onStatus(long hash, ManifestStatusPacket.Status status) {
        if (hash == announcedHash && status != ManifestStatusPacket.Status.WAITING) {
            exchangeComplete = true;
        }

        String sinceAnnounce = hash == announcedHash ? ManifestLog.since(announcedAt) : "?";
        switch (status) {
            case ALREADY_KNOWN -> MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Server already has manifest {}, no upload needed ({} after announcing)", ManifestLog.hash(hash), sinceAnnounce);
            case WAITING -> MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Server is getting manifest {} from another player or still merging it, waiting ({} after announcing)", ManifestLog.hash(hash), sinceAnnounce);
            case MERGED -> MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Server merged manifest {}, exchange complete ({} after announcing, {} after joining)", ManifestLog.hash(hash), sinceAnnounce, ManifestLog.since(loggedInAt));
        }
    }

    private void sendChunks() {
        if (upload == null) return;

        int total = upload.chunks.size();
        for (int sent = 0; sent < CHUNKS_PER_TICK && upload.nextChunk < total; sent++, upload.nextChunk++) {
            PacketDistributor.sendToServer(new ManifestChunkPacket(upload.hash, upload.nextChunk, total, upload.chunks.get(upload.nextChunk)));
        }

        if (upload.nextChunk >= total) {
            MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Sent all {} chunk(s) of manifest {} in {}, waiting for server to merge",
                    total, ManifestLog.hash(upload.hash), ManifestLog.since(upload.startedAt));
            upload = null;
        }
    }

    private static List<List<RecipeEntry>> chunk(List<RecipeEntry> entries) {
        List<List<RecipeEntry>> chunks = new ArrayList<>();
        List<RecipeEntry> current = new ArrayList<>();
        int currentBytes = 0;

        for (RecipeEntry entry : entries) {
            int size = entry.estimatedSize();
            if (size > ManifestChunkPacket.MAX_CHUNK_BYTES) {
                MixedRecipes.LOGGER.warn(ManifestLog.PREFIX + "Recipe {} is too large to upload ({} bytes), skipping", entry.id(), size);
                continue;
            }

            if (currentBytes + size > ManifestChunkPacket.MAX_CHUNK_BYTES) {
                chunks.add(current);
                current = new ArrayList<>();
                currentBytes = 0;
            }

            current.add(entry);
            currentBytes += size;
        }

        // Always send at least one chunk so an empty manifest still completes.
        if (!current.isEmpty() || chunks.isEmpty()) {
            chunks.add(current);
        }

        return chunks;
    }
}
