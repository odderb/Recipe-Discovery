package com.odder.mixedrecipes.unlocks.client;

import com.evandev.remi.feature.creativemodetab.CreativeModeTabManager;
import com.odder.mixedrecipes.MixedRecipes;
import com.odder.mixedrecipes.integrations.IntegrationFlags;
import com.odder.mixedrecipes.integrations.StackCacheManager;
import com.odder.mixedrecipes.integrations.remi.CreativeTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerChangeGameTypeEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Field;
import java.util.List;

public class ClientUnlocks {
    /** Rebuild everything that displays unlocked or unviewed recipes. */
    public void refreshViews() {
        if (Minecraft.getInstance().player == null) return;

        StackCacheManager.INSTANCE.notifyChanged();

        if (IntegrationFlags.REMI) {
            CreativeTab.refresh();
        }
    }

    @SubscribeEvent
    private void onRecipesUpdated(RecipesUpdatedEvent event) {
        ClientUnviewed.invalidate();
    }

    @SubscribeEvent
    private void onGameModeChanged(ClientPlayerChangeGameTypeEvent event) {
        StackCacheManager.INSTANCE.notifyChanged();
        MixedRecipes.LOGGER.debug("Gamemode changed, busted stack cache.");
    }

    @SubscribeEvent
    private void onScreenOpening(ScreenEvent.Opening ev) {
        if (ev.getNewScreen() instanceof InventoryScreen) {
            if (IntegrationFlags.REMI) {
                CreativeTab.refresh();
            }
        }
    }

    @SubscribeEvent
    private void onScreenInitPost(ScreenEvent.Init.Post ev) {
        if (!IntegrationFlags.REMI) return;

        try {
            Class<?> mgr = CreativeModeTabManager.class;
            Field tabsField = mgr.getDeclaredField("creativeModeTabs");
            tabsField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<CreativeModeTab> tabs = (List<CreativeModeTab>) tabsField.get(null);
            if (tabs == null || tabs.isEmpty()) return;

            CreativeModeTab unviewedTab = CreativeTab.UNVIEWED_TAB.get();
            int current = tabs.indexOf(unviewedTab);
            if (current == -1) return;

            Field indexField = mgr.getDeclaredField("indexCreativeModeTab");
            indexField.setAccessible(true);
            tabs.remove(current);
            tabs.add(Math.min(1, tabs.size()), unviewedTab);
        } catch (Exception e) {
            MixedRecipes.LOGGER.warn("failed to move unviewed tab to second position (exception={})", e.getClass());
        }
    }

//    @SubscribeEvent
//    private void onScreenRenderPost(ScreenEvent.Render.Post ev) {
//        if (!MixedRecipes.REMI_ENABLED) return;
//
//        RemiTabOverlay.render(ev.getGuiGraphics());
//    }
}
