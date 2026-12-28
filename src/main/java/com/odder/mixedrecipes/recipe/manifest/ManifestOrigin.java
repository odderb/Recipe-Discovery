package com.odder.mixedrecipes.recipe.manifest;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Where a client manifest came from, sent along with its hash so the server can decide how far to trust its entries.
 *
 * @param viewer the recipe viewer the client read its recipes from
 * @param merged whether another mod on the client merges several recipes into one, so an entry can stand for more
 *               recipes than its id names and its requirements can be looser than the real recipe's
 */
public record ManifestOrigin(Viewer viewer, boolean merged) {
    public enum Viewer {
        EMI,
        JEI
    }

    public static final StreamCodec<ByteBuf, ManifestOrigin> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Viewer.values()[i], Viewer::ordinal), ManifestOrigin::viewer,
            ByteBufCodecs.BOOL, ManifestOrigin::merged,
            ManifestOrigin::new
    );

    @Override
    public String toString() {
        return viewer + (merged ? ", merged recipes" : "");
    }
}
