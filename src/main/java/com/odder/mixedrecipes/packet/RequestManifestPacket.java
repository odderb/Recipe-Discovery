package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.MixedRecipesClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server → client: the server hasn't seen this manifest hash yet; upload the manifest.
 */
public record RequestManifestPacket(long hash) implements CustomPacketPayload {
    public static final Type<RequestManifestPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "request_manifest"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestManifestPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, RequestManifestPacket::hash,
                    RequestManifestPacket::new);

    public static void handle(RequestManifestPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof LocalPlayer) {
                MixedRecipesClient.manifestSync.onUploadRequested(packet.hash());
            }
        });
    }

    @Override public Type<RequestManifestPacket> type() { return TYPE; }
}
