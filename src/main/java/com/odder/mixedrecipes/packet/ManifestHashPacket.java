package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.recipe.manifest.ManifestOrigin;
import com.odder.mixedrecipes.unlocks.UnlockTracker;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client → server: the client's recipe viewer finished loading and its manifest has this hash and origin.
 */
public record ManifestHashPacket(long hash, ManifestOrigin origin) implements CustomPacketPayload {
    public static final Type<ManifestHashPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "manifest_hash"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManifestHashPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, ManifestHashPacket::hash,
                    ManifestOrigin.STREAM_CODEC, ManifestHashPacket::origin,
                    ManifestHashPacket::new);

    public static void handle(ManifestHashPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                UnlockTracker.INSTANCE.manifests().onHash(player, packet.hash(), packet.origin());
            }
        });
    }

    @Override public Type<ManifestHashPacket> type() { return TYPE; }
}
