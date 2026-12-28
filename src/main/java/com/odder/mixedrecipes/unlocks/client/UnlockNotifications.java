package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.function.IntConsumer;

/** Tells the local player about recipes they unlocked, the way their config asks for. */
public final class UnlockNotifications {
    private static IntConsumer listener = count -> {};

    private UnlockNotifications() {}

    /** Called with every unlock count the server reports, whatever the config says to show. For tests. */
    public static void setListener(IntConsumer listener) {
        UnlockNotifications.listener = listener;
    }

    public static void show(int count, List<Item> outputs) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || count <= 0) return;

        listener.accept(count);

        switch (Config.unlockNotification()) {
            case TOAST -> UnlockToast.addOrUpdate(mc.getToasts(), count, outputs);
            case CHAT -> mc.player.displayClientMessage(message(count), false);
            case ACTION_BAR -> mc.player.displayClientMessage(message(count), true);
            case NONE -> {}
        }
    }

    public static Component message(int count) {
        return Component.translatable(count == 1 ? "mixedrecipes.recipes_unlocked" : "mixedrecipes.recipes_unlocked_plural", count);
    }
}
