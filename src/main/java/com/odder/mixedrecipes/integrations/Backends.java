package com.odder.mixedrecipes.integrations;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.emi.EmiClientManifest;
import com.odder.mixedrecipes.integrations.jei.JeiClientManifest;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;

import java.util.Optional;

/**
 * Picks which recipe viewer powers the client. Only one backend is active at a time, in priority order.
 * Backend classes are only referenced inside their branch so they never load when the mod is absent.
 * <p>
 * Client-only: the server always uses its own index and merges whatever manifests clients upload.
 */
public final class Backends {
    public enum Backend {
        EMI,
        JEI,
        VANILLA
    }

    private Backends() {}

    public static Backend active() {
        if (IntegrationFlags.EMI) return Backend.EMI;
        if (IntegrationFlags.JEI) return Backend.JEI;
        return Backend.VANILLA;
    }

    /** The active viewer's manifest, or empty when there is no viewer (the server's vanilla base covers that). */
    public static Optional<ClientManifest> createManifest() {
        return switch (active()) {
            case EMI -> {
                MixedRecipes.LOGGER.info("EMI detected, using EMI as the client manifest source.");
                yield Optional.of(new EmiClientManifest());
            }
            case JEI -> {
                MixedRecipes.LOGGER.info("JEI detected, using JEI as the client manifest source.");
                yield Optional.of(new JeiClientManifest());
            }
            case VANILLA -> {
                MixedRecipes.LOGGER.info("No recipe viewer detected, the server's vanilla index will be used.");
                yield Optional.empty();
            }
        };
    }
}
