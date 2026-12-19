package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.MixedRecipesClient;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server → client: where the server is with a manifest the client announced. Only used for logging on the client;
 * an upload request is sent separately as {@link RequestManifestPacket}.
 */
public record ManifestStatusPacket(long hash, Status status) implements CustomPacketPayload {
    public enum Status {
        /** The server already has this manifest merged; nothing to upload. */
        ALREADY_KNOWN,
        /** Another player is uploading this manifest, or it is still merging. A MERGED status follows. */
        WAITING,
        /** The manifest is fully merged into the server's index. */
        MERGED;

        static final StreamCodec<ByteBuf, Status> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[i], Status::ordinal);
    }

    public static final Type<ManifestStatusPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "manifest_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManifestStatusPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, ManifestStatusPacket::hash,
                    Status.STREAM_CODEC, ManifestStatusPacket::status,
                    ManifestStatusPacket::new);

    public static void handle(ManifestStatusPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof LocalPlayer) {
                MixedRecipesClient.manifestSync.onStatus(packet.hash(), packet.status());
            }
        });
    }

    @Override public Type<ManifestStatusPacket> type() { return TYPE; }
}
