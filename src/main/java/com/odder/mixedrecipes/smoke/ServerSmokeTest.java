package com.odder.mixedrecipes.smoke;

import com.odder.mixedrecipes.recipe.index.ServerIndex;
import com.odder.mixedrecipes.unlocks.UnlockTracker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Dedicated server smoke test: the server boots, the {@link ServerIndex} base is built from vanilla recipes, and
 * the server keeps ticking. Then it stops itself.
 */
public final class ServerSmokeTest {
    private static final int TICKS_TO_RUN = 40;
    private static final ResourceLocation OAK_PLANKS = ResourceLocation.withDefaultNamespace("oak_planks");

    private long startedAt = -1;
    private int ticks;
    private boolean done;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private void onServerStarted(ServerStartedEvent ev) {
        if (!ev.getServer().isDedicatedServer()) return;
        startedAt = System.nanoTime();
        SmokeTest.step("Dedicated server started, running checks for {} ticks", TICKS_TO_RUN);
    }

    @SubscribeEvent
    private void onServerTick(ServerTickEvent.Post ev) {
        if (startedAt == -1 || done) return;

        MinecraftServer server = ev.getServer();
        if (++ticks < TICKS_TO_RUN) {
            if (System.nanoTime() - startedAt > SmokeTest.timeoutSeconds() * 1_000_000_000L) {
                finish(server, SmokeTest.fail("server timed out after {} ticks", ticks));
            }
            return;
        }

        finish(server, check());
    }

    private boolean check() {
        ServerIndex index = UnlockTracker.INSTANCE.index();

        int defaults = index.getDefaultUnlocks().size();
        if (defaults == 0) {
            return SmokeTest.fail("server index has no default unlocks");
        }

        var fromLog = index.getRecipeLocations(Items.OAK_LOG);
        if (!fromLog.contains(OAK_PLANKS)) {
            return SmokeTest.fail("server index doesn't link oak_log to {} (found {})", OAK_PLANKS, fromLog);
        }

        if (index.getRequirements(OAK_PLANKS).isEmpty()) {
            return SmokeTest.fail("{} has no requirements in the server index", OAK_PLANKS);
        }

        return SmokeTest.pass("dedicated server booted, built its index ({} default unlocks) and ran {} ticks in {}", defaults, ticks, SmokeTest.since(startedAt));
    }

    private void finish(MinecraftServer server, boolean recorded) {
        done = true;
        if (recorded) {
            SmokeTest.step("Stopping server");
        }
        server.halt(false);
    }
}
