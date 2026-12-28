package com.odder.mixedrecipes.packet;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.unlocks.client.UnlockNotifications;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Server → client: the player just unlocked recipes they can see, so tell them. How is up to the client's config.
 *
 * @param count   how many recipes were unlocked
 * @param outputs some of the items those recipes make, at most {@link #MAX_OUTPUTS}, for the notification to show
 */
public record RecipesUnlockedPacket(int count, List<Item> outputs) implements CustomPacketPayload {
    public static final int MAX_OUTPUTS = 32;

    public static final Type<RecipesUnlockedPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "recipes_unlocked"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipesUnlockedPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RecipesUnlockedPacket::count,
            ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list(MAX_OUTPUTS)), RecipesUnlockedPacket::outputs,
            RecipesUnlockedPacket::new);

    public static void handle(RecipesUnlockedPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> UnlockNotifications.show(packet.count(), packet.outputs()));
    }

    @Override
    public Type<RecipesUnlockedPacket> type() {
        return TYPE;
    }
}
