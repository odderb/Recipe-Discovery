package com.odder.mixedrecipes.integrations.jei;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.Backends;
import com.odder.mixedrecipes.integrations.StackCacheManager;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * Keeps track of JEI's runtime, which JEI replaces whenever recipes or resources reload.
 * Created by JEI, so this class is never loaded without it.
 */
@JeiPlugin
public final class JeiIntegration implements IModPlugin {
    private static IJeiRuntime runtime;
    private static boolean registered;

    /**
     * Whether JEI is the viewer the player actually uses. Every JEI mixin must check this: with EMI installed too,
     * EMI builds some of its recipes through JEI, and those are already handled by the EMI integration.
     */
    public static boolean isActive() {
        return Backends.active() == Backends.Backend.JEI;
    }

    /** JEI's current runtime, or empty while JEI is (re)starting or no world is loaded. */
    public static Optional<IJeiRuntime> runtime() {
        return Optional.ofNullable(runtime);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        if (!isActive()) return;

        runtime = jeiRuntime;
        if (!registered) {
            registered = true;
            StackCacheManager.INSTANCE.register(JeiStackCache.INSTANCE);
        }
        JeiStackCache.INSTANCE.markDirty();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }
}
