package com.odder.mixedrecipes.smoke;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.MixedRecipesClient;
import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.integrations.Backends;
import com.odder.mixedrecipes.recipe.index.RecipeEntry;
import com.odder.mixedrecipes.recipe.manifest.ClientManifest;
import com.odder.mixedrecipes.unlocks.UnlockTracker;
import com.odder.mixedrecipes.unlocks.client.ClientUnviewed;
import com.odder.mixedrecipes.unlocks.client.RecipeGate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;
import java.util.stream.Stream;

/**
 * Client smoke test, started with {@code --quickPlaySingleplayer} (or {@code --quickPlayMultiplayer}):
 * <ol>
 *     <li>joins the world,</li>
 *     <li>waits for the manifest exchange to finish (skipped when no recipe viewer is installed),</li>
 *     <li>in singleplayer, gives the player an oak log and waits for oak planks to unlock,</li>
 *     <li>opens the inventory for a few seconds so the recipe viewer's screen mixins run,</li>
 *     <li>in singleplayer, views the oak planks recipe and checks that only that recipe stops being unviewed,</li>
 * </ol>
 * then quits the game.
 */
public final class ClientSmokeTest {
    private static final int NO_BACKEND_WAIT_TICKS = 40;
    private static final int INVENTORY_TICKS = 60;
    private static final int VIEWING_TICKS = 40;
    private static final ResourceLocation OAK_PLANKS = ResourceLocation.withDefaultNamespace("oak_planks");
    private static final ResourceLocation OAK_WOOD = ResourceLocation.withDefaultNamespace("oak_wood");

    // Stand-ins for recipes only another player's viewer has. The second is added after the player has seen its input.
    private static final ResourceLocation FOREIGN = ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "smoke_foreign");
    private static final ResourceLocation FOREIGN_LATE = ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "smoke_foreign_late");

    private enum Stage { LOADING, JOINING, EXCHANGING, UNLOCKING, INVENTORY, VIEWING, DONE }

    private Stage stage = Stage.LOADING;
    private long startedAt = -1;
    private long stageStartedAt;
    private int stageTicks;
    private int reportedUnlocks;

    @SubscribeEvent
    private void onSystemMessage(ClientChatReceivedEvent.System ev) {
        if (ev.getMessage().getContents() instanceof TranslatableContents text && text.getKey().startsWith("mixedrecipes.recipes_unlocked")) {
            reportedUnlocks += Integer.parseInt(String.valueOf(text.getArgs()[0]));
        }
    }

    @SubscribeEvent
    private void onClientTick(ClientTickEvent.Post ev) {
        if (stage == Stage.DONE) return;

        Minecraft mc = Minecraft.getInstance();
        stageTicks++;

        if (startedAt == -1) {
            startedAt = System.nanoTime();
            advance(Stage.JOINING, "Client is ticking, waiting to join a world");
            return;
        }

        if (System.nanoTime() - startedAt > SmokeTest.timeoutSeconds() * 1_000_000_000L) {
            finish(mc, SmokeTest.fail("timed out during {} after {}", stage, SmokeTest.since(startedAt)));
            return;
        }

        switch (stage) {
            case JOINING -> {
                if (mc.player != null && mc.level != null && mc.getConnection() != null) {
                    advance(Stage.EXCHANGING, "Joined {} world", mc.getSingleplayerServer() != null ? "singleplayer" : "multiplayer");
                }
            }
            case EXCHANGING -> {
                var sync = MixedRecipesClient.manifestSync;
                if (sync.isExchangeComplete()) {
                    advance(Stage.UNLOCKING, "Manifest exchange complete");
                } else if (!sync.hasManifest() && stageTicks >= NO_BACKEND_WAIT_TICKS) {
                    advance(Stage.UNLOCKING, "No recipe viewer manifest, skipping exchange");
                }
            }
            case UNLOCKING -> tickUnlocking(mc);
            case INVENTORY -> {
                if (!(mc.screen instanceof InventoryScreen)) {
                    mc.setScreen(new InventoryScreen(mc.player));
                }
                if (stageTicks >= INVENTORY_TICKS) {
                    if (mc.getSingleplayerServer() != null) {
                        advance(Stage.VIEWING, "Inventory rendered, viewing {}", OAK_PLANKS);
                    } else {
                        pass(mc);
                    }
                }
            }
            case VIEWING -> tickViewing(mc);
            default -> {}
        }
    }

    private void tickUnlocking(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            advance(Stage.INVENTORY, "Multiplayer, skipping unlock check; opening inventory");
            return;
        }

        var unlocks = mc.player.getData(Attachments.UNLOCKED_RECIPES);
        if (stageTicks == 1) {
            if (unlocks.isEmpty()) {
                finish(mc, SmokeTest.fail("player has no unlocked recipes after joining (default unlocks missing)"));
                return;
            }
            if (unlocks.contains(OAK_PLANKS)) {
                SmokeTest.step("{} was already unlocked; the world isn't fresh, the unlock check proves nothing", OAK_PLANKS);
            } else if (!ClientUnviewed.recipes().isEmpty()) {
                finish(mc, SmokeTest.fail("{} recipes are already unviewed on a fresh player", ClientUnviewed.recipes().size()));
                return;
            }

            var playerId = mc.player.getUUID();
            server.execute(() -> {
                var serverPlayer = server.getPlayerList().getPlayer(playerId);
                if (serverPlayer != null) {
                    UnlockTracker.INSTANCE.index().enqueue("smoke", List.of(foreignRecipe(FOREIGN)),
                            () -> serverPlayer.getInventory().add(new ItemStack(Items.OAK_LOG)));
                }
            });
            SmokeTest.step("Gave the player an oak log ({} recipes unlocked so far), waiting for {}", unlocks.size(), OAK_PLANKS);
            return;
        }

        if (unlocks.contains(OAK_PLANKS)) {
            advance(Stage.INVENTORY, "{} unlocked, opening inventory", OAK_PLANKS);
        }
    }

    private void tickViewing(Minecraft mc) {
        if (stageTicks == 1) {
            if (!ClientUnviewed.isUnviewed(OAK_PLANKS) || !ClientUnviewed.isUnviewed(OAK_WOOD)) {
                finish(mc, SmokeTest.fail("{} and {} should be unviewed after unlocking", OAK_PLANKS, OAK_WOOD));
                return;
            }
            if (!ClientUnviewed.items().contains(new ItemStack(Items.OAK_PLANKS))) {
                finish(mc, SmokeTest.fail("oak planks should be highlighted while {} is unviewed", OAK_PLANKS));
                return;
            }

            // The recipe from "another viewer" unlocks as well, but must not be counted.
            int expected = ClientUnviewed.recipes().size() - 1;
            if (!ClientUnviewed.isUnviewed(FOREIGN) || reportedUnlocks != expected) {
                finish(mc, SmokeTest.fail("the player was told about {} unlocked recipes instead of {}", reportedUnlocks, expected));
                return;
            }
            if (MixedRecipesClient.manifestSync.hasManifest()) {
                if (brewingWith(Items.NETHER_WART).isEmpty() || brewingWith(Items.GHAST_TEAR).isEmpty()) {
                    finish(mc, SmokeTest.fail("the manifest has no brewing recipes"));
                    return;
                }
                if (Stream.of(Items.NETHER_WART, Items.GHAST_TEAR).flatMap(item -> brewingWith(item).stream()).anyMatch(RecipeGate::isUnlocked)) {
                    finish(mc, SmokeTest.fail("brewing recipes are unlocked before seeing their ingredients"));
                    return;
                }
            }
            MixedRecipesClient.manifestSync.manifest().ifPresent(manifest -> announceAgain(mc, manifest.hash()));

            Backends.Backend viewer = Backends.active();
            if (viewer == Backends.Backend.EMI) {
                if (!EmiSmokeActions.openRecipesFor(Items.OAK_PLANKS)) {
                    finish(mc, SmokeTest.fail("EMI didn't open its recipe screen"));
                }
            } else if (viewer == Backends.Backend.JEI) {
                var problem = JeiSmokeActions.findProblem(OAK_PLANKS);
                if (problem.isPresent()) {
                    finish(mc, SmokeTest.fail(problem.get()));
                } else if (!JeiSmokeActions.openRecipesFor(Items.OAK_PLANKS)) {
                    finish(mc, SmokeTest.fail("JEI didn't open its recipe screen"));
                }
            } else {
                ClientUnviewed.markViewed(List.of(OAK_PLANKS));
            }
            return;
        }

        // Give the server time to sync back, so this also catches it not having recorded the view.
        if (stageTicks < VIEWING_TICKS) return;

        var serverPlayer = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
        var onServer = serverPlayer.getData(Attachments.UNVIEWED_RECIPES);
        if (ClientUnviewed.isUnviewed(OAK_PLANKS) || onServer.contains(OAK_PLANKS)) {
            finish(mc, SmokeTest.fail("{} is still unviewed after viewing it", OAK_PLANKS));
        } else if (ClientUnviewed.items().contains(new ItemStack(Items.OAK_PLANKS))) {
            finish(mc, SmokeTest.fail("oak planks are still highlighted after viewing {}", OAK_PLANKS));
        } else if (!ClientUnviewed.isUnviewed(OAK_WOOD) || !onServer.contains(OAK_WOOD)) {
            finish(mc, SmokeTest.fail("viewing {} also marked {} as viewed", OAK_PLANKS, OAK_WOOD));
        } else if (MixedRecipesClient.manifestSync.hasManifest() && !serverPlayer.getData(Attachments.UNLOCKED_RECIPES).contains(FOREIGN_LATE)) {
            finish(mc, SmokeTest.fail("seen items weren't rechecked after announcing a manifest the server already has"));
        } else if (!brewingWith(Items.NETHER_WART).stream().allMatch(RecipeGate::isUnlocked)) {
            finish(mc, SmokeTest.fail("brewing with nether wart is still locked after seeing it and a potion"));
        } else if (brewingWith(Items.GHAST_TEAR).stream().anyMatch(RecipeGate::isUnlocked)) {
            finish(mc, SmokeTest.fail("brewing with a ghast tear unlocked without seeing one"));
        } else if (MixedRecipesClient.manifestSync.hasManifest() && !ClientUnviewed.items().contains(PotionContents.createItemStack(Items.POTION, Potions.AWKWARD))) {
            finish(mc, SmokeTest.fail("awkward potions should be highlighted after unlocking them"));
        } else if (ClientUnviewed.items().contains(PotionContents.createItemStack(Items.POTION, Potions.REGENERATION))) {
            finish(mc, SmokeTest.fail("regeneration potions are highlighted, but only awkward ones were unlocked"));
        } else {
            pass(mc);
        }
    }

    /** Does what joining with a manifest the server already has does, with a recipe added since the last check. */
    private static void announceAgain(Minecraft mc, long hash) {
        var server = mc.getSingleplayerServer();
        var playerId = mc.player.getUUID();
        server.execute(() -> UnlockTracker.INSTANCE.index().enqueue("smoke-late", List.of(foreignRecipe(FOREIGN_LATE)), () -> {
            var serverPlayer = server.getPlayerList().getPlayer(playerId);
            UnlockTracker.INSTANCE.manifests().onHash(serverPlayer, hash);
            serverPlayer.getInventory().add(new ItemStack(Items.NETHER_WART));
            serverPlayer.getInventory().add(PotionContents.createItemStack(Items.POTION, Potions.WATER));
        }));
    }

    /** The viewer's recipes that brew a drinkable potion with this ingredient. Empty without a viewer. */
    private static List<ResourceLocation> brewingWith(Item ingredient) {
        return MixedRecipesClient.manifestSync.manifest().map(ClientManifest::entries).orElse(List.of()).stream()
                .filter(entry -> entry.outputs().contains(Items.POTION))
                .filter(entry -> entry.requirements().stream().anyMatch(oneOf -> oneOf.contains(Items.POTION)))
                .filter(entry -> entry.requirements().stream().anyMatch(oneOf -> oneOf.contains(ingredient)))
                .map(RecipeEntry::id)
                .toList();
    }

    private static RecipeEntry foreignRecipe(ResourceLocation id) {
        return new RecipeEntry(id, List.of(List.of(Items.OAK_LOG)), List.of(Items.DIAMOND), false);
    }

    private void pass(Minecraft mc) {
        mc.setScreen(null);
        finish(mc, SmokeTest.pass("client joined, exchanged its manifest, unlocked and viewed recipes and rendered its screens in {}", SmokeTest.since(startedAt)));
    }

    private void advance(Stage next, String message, Object... args) {
        if (stage != Stage.LOADING) {
            SmokeTest.step(message + " ({} took {})", append(args, stage, SmokeTest.since(stageStartedAt)));
        } else {
            SmokeTest.step(message, args);
        }
        stage = next;
        stageStartedAt = System.nanoTime();
        stageTicks = 0;
    }

    private void finish(Minecraft mc, boolean recorded) {
        stage = Stage.DONE;
        if (recorded) {
            SmokeTest.step("Quitting game");
        }
        mc.stop();
    }

    private static Object[] append(Object[] args, Object... extra) {
        Object[] all = new Object[args.length + extra.length];
        System.arraycopy(args, 0, all, 0, args.length);
        System.arraycopy(extra, 0, all, args.length, extra.length);
        return all;
    }
}
