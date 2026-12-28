package com.odder.mixedrecipes.packet;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class Packets {
    private static final String VERSION = "4";

    public static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar(VERSION);
        reg.playToServer(
            MarkViewedPacket.TYPE,
            MarkViewedPacket.STREAM_CODEC,
            MarkViewedPacket::handle
        );
        reg.playToClient(
            NotifyUnlocksPacket.TYPE,
            NotifyUnlocksPacket.STREAM_CODEC,
            NotifyUnlocksPacket::handle
        );
        reg.playToClient(
            RecipesUnlockedPacket.TYPE,
            RecipesUnlockedPacket.STREAM_CODEC,
            RecipesUnlockedPacket::handle
        );
        reg.playToServer(
            ManifestHashPacket.TYPE,
            ManifestHashPacket.STREAM_CODEC,
            ManifestHashPacket::handle
        );
        reg.playToClient(
            RequestManifestPacket.TYPE,
            RequestManifestPacket.STREAM_CODEC,
            RequestManifestPacket::handle
        );
        reg.playToClient(
            ManifestStatusPacket.TYPE,
            ManifestStatusPacket.STREAM_CODEC,
            ManifestStatusPacket::handle
        );
        reg.playToServer(
            ManifestChunkPacket.TYPE,
            ManifestChunkPacket.STREAM_CODEC,
            ManifestChunkPacket::handle
        );
    }
}
