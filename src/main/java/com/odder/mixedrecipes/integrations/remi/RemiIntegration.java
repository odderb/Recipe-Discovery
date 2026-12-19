package com.odder.mixedrecipes.integrations.remi;

import com.evandev.remi.integration.emi.StackManager;
import com.odder.mixedrecipes.integrations.StackCacheManager;
import net.neoforged.bus.api.IEventBus;

/**
 * Entry point for REMI integration. Only call when REMI is loaded.
 */
public final class RemiIntegration {
    private RemiIntegration() {}

    public static void init(IEventBus modEventBus) {
        // Creative tab only exists for REMI integration
        CreativeTab.register(modEventBus);

        // REMI keeps its own stack groups; rebuild them after our caches are invalidated.
        // Lambda (not a method ref) so StackManager is only resolved when this actually runs, which is client-side.
        StackCacheManager.INSTANCE.addChangeListener(() -> StackManager.invalidateStacks());
    }
}
