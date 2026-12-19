package com.odder.mixedrecipes.integrations;

import com.odder.mixedrecipes.events.StackCacheRebuiltEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.*;

public class StackCacheManager {
    public static final StackCacheManager INSTANCE = new StackCacheManager();

    private final Collection<StackCache> caches = new ArrayList<>();
    private final HashSet<StackCache> busyCaches = new HashSet<>();
    private final List<Runnable> changeListeners = new ArrayList<>();

    public void notifyChanged() {
        caches.forEach(StackCache::markDirty);
        busyCaches.addAll(caches);

        changeListeners.forEach(Runnable::run);
    }

    public void register(StackCache cache) {
        caches.add(cache);
    }

    /** Runs on every {@link #notifyChanged()}, after all registered caches have been marked dirty. */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    @SubscribeEvent
    private void onClientTick(ClientTickEvent.Post ev) {
        for (StackCache cache : new HashSet<>(busyCaches)) {
            if (!cache.isBusy()) {
                busyCaches.remove(cache);
                NeoForge.EVENT_BUS.post(new StackCacheRebuiltEvent(cache));
            }
        }
    }
}
