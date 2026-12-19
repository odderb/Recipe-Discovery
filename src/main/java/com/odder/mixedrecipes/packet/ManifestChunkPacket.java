package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import com.odder.mixedrecipes.unlocks.UnlockTracker;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Client → server: one slice of a manifest upload. Chunks are sized to stay under the vanilla
 * serverbound payload limit and are sent a few per tick.
 */
public record ManifestChunkPacket(long hash, int index, int total, List<RecipeEntry> entries) implements CustomPacketPayload {
    /** Encoded size budget per chunk; vanilla's serverbound custom payload limit is 32767 bytes. */
    public static final int MAX_CHUNK_BYTES = 24 * 1024;

    public static final Type<ManifestChunkPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "manifest_chunk"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManifestChunkPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, ManifestChunkPacket::hash,
                    ByteBufCodecs.VAR_INT, ManifestChunkPacket::index,
                    ByteBufCodecs.VAR_INT, ManifestChunkPacket::total,
                    RecipeEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), ManifestChunkPacket::entries,
                    ManifestChunkPacket::new);

    public static void handle(ManifestChunkPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                UnlockTracker.INSTANCE.manifests().onChunk(player, packet.hash(), packet.index(), packet.total(), packet.entries());
            }
        });
    }

    @Override public Type<ManifestChunkPacket> type() { return TYPE; }
}
