package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.attachment.Attachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashSet;
import java.util.List;

/** Client → server: the player has looked at these recipes, so stop flagging them as unviewed. */
public record MarkViewedPacket(List<ResourceLocation> recipeIds) implements CustomPacketPayload {
    /** Encoded size budget per packet; vanilla's serverbound custom payload limit is 32767 bytes. */
    public static final int MAX_BYTES = 24 * 1024;

    public static final Type<MarkViewedPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "mark_viewed"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarkViewedPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), MarkViewedPacket::recipeIds,
                    MarkViewedPacket::new);

    /** Upper bound on the encoded size of one id: VarInt length prefix + ASCII id. */
    public static int estimatedSize(ResourceLocation id) {
        return 5 + id.toString().length();
    }

    public static void handle(MarkViewedPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                var unviewed = new HashSet<>(player.getData(Attachments.UNVIEWED_RECIPES));
                boolean changed = false;
                for (ResourceLocation id : packet.recipeIds()) {
                    changed |= unviewed.remove(id);
                }
                if (changed) {
                    player.setData(Attachments.UNVIEWED_RECIPES, unviewed);
                }
            }
        });
    }

    @Override public Type<MarkViewedPacket> type() { return TYPE; }
}