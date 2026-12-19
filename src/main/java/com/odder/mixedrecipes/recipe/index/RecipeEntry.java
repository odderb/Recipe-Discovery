package com.odder.mixedrecipes.recipe.index;

import com.odder.mixedrecipes.unlocks.requirements.OneOfRequirement;
import com.odder.mixedrecipes.unlocks.requirements.RecipeUnlockRequirement;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.stream.Stream;

/**
 * Everything the server needs to know to unlock one recipe. Produced by the server's vanilla source and by
 * client manifests, and sent over the network as-is.
 *
 * @param id            recipe id, the key unlocks are stored under
 * @param requirements  one entry per input: the player must have seen at least one item of each
 * @param outputs       items the recipe produces, which the client highlights while the recipe is unviewed
 * @param defaultUnlock whether every player gets this recipe without meeting the requirements
 */
public record RecipeEntry(
        ResourceLocation id,
        List<List<Item>> requirements,
        List<Item> outputs,
        boolean defaultUnlock
) {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Item>> ITEM_LIST =
            ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeEntry> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, RecipeEntry::id,
            ITEM_LIST.apply(ByteBufCodecs.list()), RecipeEntry::requirements,
            ITEM_LIST, RecipeEntry::outputs,
            ByteBufCodecs.BOOL, RecipeEntry::defaultUnlock,
            RecipeEntry::new
    );

    public List<RecipeUnlockRequirement> toRequirements() {
        return requirements.stream()
                .<RecipeUnlockRequirement>map(oneOf -> {
                    var req = new OneOfRequirement();
                    oneOf.forEach(req::addContributor);
                    return req;
                })
                .toList();
    }

    public Stream<Item> inputItems() {
        return requirements.stream().flatMap(List::stream).distinct();
    }

    /**
     * Upper bound on encoded size in bytes. Items are sent as registry ids (VarInt, at most 3 bytes below 2M entries).
     */
    public int estimatedSize() {
        int size = 5 + id.toString().length(); // VarInt length prefix + ASCII id
        size += 5; // requirements list length
        for (List<Item> oneOf : requirements) {
            size += 5 + oneOf.size() * 3;
        }
        size += 5 + outputs.size() * 3;
        size += 1; // defaultUnlock
        return size;
    }
}
