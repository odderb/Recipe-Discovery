package com.odder.mixedrecipes;

import com.odder.mixedrecipes.smoke.ClientSmokeTest;
import com.odder.mixedrecipes.smoke.SmokeTest;
import com.odder.mixedrecipes.unlocks.client.ClientManifestSync;
import com.odder.mixedrecipes.unlocks.client.ClientUnlocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = MixedRecipes.MODID, dist = Dist.CLIENT)
public class MixedRecipesClient {
    public static final ClientUnlocks unlocks = new ClientUnlocks();
    public static final ClientManifestSync manifestSync = new ClientManifestSync();

    public MixedRecipesClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.Client.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.register(unlocks);
        NeoForge.EVENT_BUS.register(manifestSync);

        if (SmokeTest.isMode("client")) {
            NeoForge.EVENT_BUS.register(new ClientSmokeTest());
        }
    }
}
