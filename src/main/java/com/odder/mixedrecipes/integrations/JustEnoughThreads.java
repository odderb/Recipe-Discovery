package com.odder.mixedrecipes.integrations;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;

/**
 * Just Enough Threads speeds up JEI partly by merging recipes of some mods (Tinkers casting, Mekanism liquifier and
 * others) into one recipe listing every input. Such an entry is keyed by one of the merged recipes' ids but unlocks
 * from any of their inputs. Read through its config by name, so this never loads its classes.
 * <p>
 * It hooks into the other mods' JEI plugins, which EMI also runs when JEI is installed, so this applies whichever
 * viewer the client uses.
 */
public final class JustEnoughThreads {
    private static final String MOD_ID = "justenoughthreads";
    private static final String MASTER_SWITCH = "general.enabled";
    private static final String CONTENT_SECTION = "jeiContent";

    private JustEnoughThreads() {}

    /** Whether it is installed with at least one option on that merges or drops recipes. */
    public static boolean mergesRecipes() {
        if (!ModList.get().isLoaded(MOD_ID)) return false;

        UnmodifiableConfig config = clientConfig();
        // Its options default to on, so without a readable config assume they are.
        if (config == null) return true;

        if (Boolean.FALSE.equals(config.get(MASTER_SWITCH))) return false;
        if (!(config.get(CONTENT_SECTION) instanceof UnmodifiableConfig content)) return true;

        // Every recipe-merging option is named compact* or aggressive*; checking the prefixes covers new ones too.
        for (UnmodifiableConfig.Entry option : content.entrySet()) {
            String name = option.getKey();
            Object value = option.getValue();
            if ((name.startsWith("compact") || name.startsWith("aggressive")) && Boolean.TRUE.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static UnmodifiableConfig clientConfig() {
        for (ModConfig config : ModConfigs.getModConfigs(MOD_ID)) {
            if (config.getType() == ModConfig.Type.CLIENT && config.getLoadedConfig() != null) {
                return config.getLoadedConfig().config();
            }
        }
        return null;
    }
}
