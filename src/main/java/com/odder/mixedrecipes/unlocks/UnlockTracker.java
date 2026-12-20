package com.odder.mixedrecipes.unlocks;

import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.attachment.Attachments;
import com.odder.mixedrecipes.packet.NotifyUnlocksPacket;
import com.odder.mixedrecipes.recipe.index.ServerIndex;
import com.odder.mixedrecipes.recipe.manifest.ManifestLog;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.*;
import java.util.stream.Collectors;

public class UnlockTracker {
    public static final UnlockTracker INSTANCE = new UnlockTracker();

    private final ServerIndex index = new ServerIndex();
    private final ManifestSync manifests = new ManifestSync(index, this::onManifestMerged, this::recheckUnlocks);

    private final HashMap<ServerPlayer, Collection<ResourceLocation>> owedUnlocks = new HashMap<>();

    public ManifestSync manifests() {
        return manifests;
    }

    public ServerIndex index() {
        return index;
    }

    public void registerUnlock(ServerPlayer player, Collection<ResourceLocation> recipeIds) {
        owedUnlocks.putIfAbsent(player, new ArrayList<>());
        owedUnlocks.get(player).addAll(recipeIds);
    }

    public void initializeForPlayer(ServerPlayer player) {
        var unlocks = player.getData(Attachments.UNLOCKED_RECIPES);
        if (unlocks.isEmpty()) {
            registerUnlock(player, index.getDefaultUnlocks());
        } else {
            // Defaults can change between sessions (mods, datapacks, client manifests), so top them up.
            grantMissingDefaults(player);
        }
    }

    @SubscribeEvent
    private void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            initializeForPlayer(serverPlayer);
        }
    }

    @SubscribeEvent
    private void onPlayerLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            manifests.onLogout(serverPlayer);
            owedUnlocks.remove(serverPlayer);
        }
    }

    @SubscribeEvent
    private void onServerStarted(ServerStartedEvent ev) {
        rebuild(ev.getServer(), "server started");
    }

    @SubscribeEvent
    private void onDatapackSync(OnDatapackSyncEvent ev) {
        // A null player means datapacks were reloaded for everyone (/reload), not a single player joining.
        if (ev.getPlayer() != null) return;
        rebuild(ev.getPlayerList().getServer(), "datapack reload");
    }

    private void rebuild(MinecraftServer server, String reason) {
        index.rebuildBase(server);
        manifests.reset(reason);
    }

    @SubscribeEvent
    private void onServerTick(ServerTickEvent.Post ev) {
        index.tick();

        for (ServerPlayer player : ev.getServer().getPlayerList().getPlayers()) {
            handleOwedRecipes(player);
            checkUnlocksForPlayer(player);
        }
    }

    /** A client manifest finished merging: new recipes and defaults may now apply to items players already have. */
    private void onManifestMerged(long hash) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        long start = System.nanoTime();
        var players = server.getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            recheckUnlocks(player);
        }

        MixedRecipes.LOGGER.info(ManifestLog.PREFIX + "Rechecked unlocks for {} player(s) after manifest {} merged in {}", players.size(), ManifestLog.hash(hash), ManifestLog.since(start));
    }

    /** Unlock what the player already qualifies for, for when they or the index may have changed since the last check. */
    private void recheckUnlocks(ServerPlayer player) {
        grantMissingDefaults(player);
        unlockFromItems(player, player.getData(Attachments.SEEN_ITEMS).stream().map(Holder::value).toList());
    }

    private void grantMissingDefaults(ServerPlayer player) {
        var unlocks = player.getData(Attachments.UNLOCKED_RECIPES);
        var defaults = index.getDefaultUnlocks();
        if (unlocks.containsAll(defaults)) return;

        var updated = new HashSet<>(unlocks);
        updated.addAll(defaults);
        player.setData(Attachments.UNLOCKED_RECIPES, updated);
        PacketDistributor.sendToPlayer(player, new NotifyUnlocksPacket());
    }

    private void checkUnlocksForPlayer(ServerPlayer player) {
        var seen = new HashSet<>(player.getData(Attachments.SEEN_ITEMS));
        var newlySeen = new HashSet<Holder<Item>>();
        var scanned = new ArrayList<ItemStack>();
        var inv = player.getInventory();
        scanned.addAll(inv.armor);
        scanned.addAll(inv.items);
        scanned.addAll(inv.offhand);
        for (ItemStack stack : scanned) {
            if (stack.isEmpty()) continue;

            if (!seen.contains(stack.getItemHolder())) {
                newlySeen.add(stack.getItemHolder());
            }
        }

        if (newlySeen.isEmpty()) return;

        seen.addAll(newlySeen);
        player.setData(Attachments.SEEN_ITEMS, seen);
        unlockFromItems(player, newlySeen.stream().map(Holder::value).toList());
    }

    /** Unlock every recipe involving one of {@code items} whose requirements the player now meets. */
    private void unlockFromItems(ServerPlayer player, Collection<Item> items) {
        Set<Item> seen = player.getData(Attachments.SEEN_ITEMS).stream().map(Holder::value).collect(Collectors.toSet());
        var alreadyUnlocked = player.getData(Attachments.UNLOCKED_RECIPES);
        var alreadyOwed = owedUnlocks.getOrDefault(player, List.of());

        Set<ResourceLocation> unlocked = new LinkedHashSet<>();
        for (Item item : items) {
            for (var location : index.getRecipeLocations(item)) {
                if (unlocked.contains(location) || alreadyUnlocked.contains(location) || alreadyOwed.contains(location)) continue;

                boolean satisfied = index.getRequirements(location).stream().allMatch(req -> req.check(player, seen));
                if (satisfied) {
                    unlocked.add(location);
                }
            }
        }

        if (unlocked.isEmpty()) return;

        registerUnlock(player, unlocked);

        // Recipes only other players' viewers have are unlocked too, in case this player switches, but aren't news.
        long visible = unlocked.stream().filter(id -> manifests.isVisibleTo(player, id)).count();
        if (visible == 0) return;

        String key = visible == 1 ? "mixedrecipes.recipes_unlocked" : "mixedrecipes.recipes_unlocked_plural";
        player.sendSystemMessage(Component.translatable(key, visible));
    }

    private void handleOwedRecipes(ServerPlayer player) {
        if (!owedUnlocks.containsKey(player)) return;

        var recipes = owedUnlocks.get(player);
        var unviewed = new HashSet<>(player.getData(Attachments.UNVIEWED_RECIPES));
        var unlocks = new HashSet<>(player.getData(Attachments.UNLOCKED_RECIPES));

        MinecraftServer server = player.getServer();

        if (server == null) {
            server = ServerLifecycleHooks.getCurrentServer();
        }

        if (server == null) return;

        var recipeManager = server.getRecipeManager();

        List<RecipeHolder<?>> vanillaRecipeUnlocks = new ArrayList<>();
        unlocks.addAll(recipes);

        for (ResourceLocation loc : recipes) {
            // Only recipes the server's RecipeManager knows can go in the vanilla recipe book.
            recipeManager.byKey(loc).ifPresent(vanillaRecipeUnlocks::add);

            // Everyone starts with the defaults, so they aren't news.
            if (!index.getDefaultUnlocks().contains(loc)) {
                unviewed.add(loc);
            }
        }

        player.awardRecipes(vanillaRecipeUnlocks);

        player.setData(Attachments.UNVIEWED_RECIPES, unviewed);

        if (!unlocks.isEmpty()) {
            // ensure all default unlocks are given
            unlocks.addAll(index.getDefaultUnlocks());

            player.setData(Attachments.UNLOCKED_RECIPES, unlocks);

            PacketDistributor.sendToPlayer(player, new NotifyUnlocksPacket());

            MixedRecipes.LOGGER.debug("Player {} unlocked {} recipes", player.getStringUUID(), recipes.size());
        }

        owedUnlocks.remove(player);
    }
}
