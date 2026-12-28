package com.odder.mixedrecipes;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue HIDE_LOCKED_RECIPES = BUILDER.define("hide_locked_recipes", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** Per-world settings. The server's values are synced to clients, so the client may read them too. */
    public static final class Server {
        private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        public static final ModConfigSpec.IntValue SCAN_INTERVAL_TICKS = BUILDER
                .comment("How often, in ticks, player inventories are scanned for newly discovered items.",
                        "Higher values are cheaper on busy servers but unlock recipes a little later.")
                .defineInRange("scan_interval_ticks", 5, 1, 200);

        public static final ModConfigSpec.BooleanValue REVEAL_SEEN_INPUTS = BUILDER
                .comment("Whether locked recipes show the inputs the player has already discovered, and how many they have found.",
                        "When false, every input of a locked recipe stays hidden.")
                .define("reveal_seen_inputs", true);

        public static final ModConfigSpec.ConfigValue<List<? extends String>> UNGATED_NAMESPACES = BUILDER
                .comment("Recipe id namespaces that are always unlocked, e.g. \"minecraft\" or \"create\".",
                        "Changes apply on /reload or restart.")
                .defineListAllowEmpty("ungated_namespaces", List.of(), () -> "", Config::isResourceLocationPart);

        public static final ModConfigSpec.ConfigValue<List<? extends String>> UNGATED_RECIPE_TYPES = BUILDER
                .comment("Recipe types whose recipes are always unlocked, e.g. \"minecraft:stonecutting\".",
                        "Only applies to recipes the server knows; recipes only a client's recipe viewer has can't be matched by type.",
                        "Changes apply on /reload or restart.")
                .defineListAllowEmpty("ungated_recipe_types", List.of(), () -> "", Config::isResourceLocation);

        public static final ModConfigSpec.ConfigValue<List<? extends String>> UNGATED_RECIPES = BUILDER
                .comment("Individual recipe ids that are always unlocked, e.g. \"minecraft:crafting_table\".",
                        "Changes apply on /reload or restart.")
                .defineListAllowEmpty("ungated_recipes", List.of(), () -> "", Config::isResourceLocation);

        public static final ModConfigSpec SPEC = BUILDER.build();

        private Server() {}
    }

    /** How the local player is told about recipes they unlock. */
    public enum UnlockNotification { TOAST, CHAT, ACTION_BAR, NONE }

    /** Settings for this client only. */
    public static final class Client {
        private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        public static final ModConfigSpec.EnumValue<UnlockNotification> UNLOCK_NOTIFICATION = BUILDER
                .comment("How to show newly unlocked recipes: TOAST, CHAT, ACTION_BAR or NONE.",
                        "TOAST replaces vanilla's recipe toast, so recipes only your recipe viewer knows are included too.")
                .defineEnum("unlock_notification", UnlockNotification.TOAST);

        public static final ModConfigSpec SPEC = BUILDER.build();

        private Client() {}
    }

    public static UnlockNotification unlockNotification() {
        return Client.SPEC.isLoaded() ? Client.UNLOCK_NOTIFICATION.get() : Client.UNLOCK_NOTIFICATION.getDefault();
    }

    /** Whether locked recipes may show inputs the player has seen. True until the server's config is available. */
    public static boolean revealSeenInputs() {
        return !Server.SPEC.isLoaded() || Server.REVEAL_SEEN_INPUTS.get();
    }

    public static int scanIntervalTicks() {
        return Server.SPEC.isLoaded() ? Server.SCAN_INTERVAL_TICKS.get() : Server.SCAN_INTERVAL_TICKS.getDefault();
    }

    private static boolean isResourceLocation(Object value) {
        return value instanceof String s && ResourceLocation.tryParse(s) != null;
    }

    private static boolean isResourceLocationPart(Object value) {
        return value instanceof String s && !s.isEmpty() && ResourceLocation.isValidNamespace(s);
    }
}
