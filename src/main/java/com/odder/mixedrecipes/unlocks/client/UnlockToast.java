package com.odder.mixedrecipes.unlocks.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Like vanilla's recipe toast, but for any recipe the mod unlocks, including ones only the recipe viewer knows.
 * Cycles through what the unlocked recipes make and adds up unlocks that arrive while it is showing.
 */
public class UnlockToast implements Toast {
    private static final ResourceLocation BACKGROUND_SPRITE = ResourceLocation.withDefaultNamespace("toast/recipe");
    private static final Component TITLE = Component.translatable("recipe.toast.title");
    private static final long DISPLAY_TIME = 5000L;
    private static final int MAX_ICONS = 64;

    private final Set<Item> icons = new LinkedHashSet<>();
    private List<ItemStack> iconStacks = List.of();
    private int count;
    private long lastChanged;
    private boolean changed;

    private UnlockToast(int count, List<Item> outputs) {
        add(count, outputs);
        changed = false;
    }

    public static void addOrUpdate(ToastComponent toasts, int count, List<Item> outputs) {
        UnlockToast toast = toasts.getToast(UnlockToast.class, NO_TOKEN);
        if (toast == null) {
            toasts.addToast(new UnlockToast(count, outputs));
        } else {
            toast.add(count, outputs);
        }
    }

    private void add(int count, List<Item> outputs) {
        this.count += count;
        for (Item item : outputs) {
            if (icons.size() >= MAX_ICONS) break;
            icons.add(item);
        }
        iconStacks = icons.isEmpty() ? List.of(new ItemStack(Items.KNOWLEDGE_BOOK)) : new ArrayList<>(icons.stream().map(ItemStack::new).toList());
        changed = true;
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long timeSinceLastVisible) {
        if (changed) {
            lastChanged = timeSinceLastVisible;
            changed = false;
        }

        double displayTime = DISPLAY_TIME * toasts.getNotificationDisplayTimeMultiplier();
        var font = toasts.getMinecraft().font;

        g.blitSprite(BACKGROUND_SPRITE, 0, 0, width(), height());
        g.drawString(font, TITLE, 30, 7, 0xFF500050, false);
        g.drawString(font, UnlockNotifications.message(count), 30, 18, 0xFF000000, false);

        int index = (int) (timeSinceLastVisible / Math.max(1.0, displayTime / iconStacks.size()) % iconStacks.size());
        g.renderFakeItem(iconStacks.get(index), 8, 8);

        return timeSinceLastVisible - lastChanged >= displayTime ? Visibility.HIDE : Visibility.SHOW;
    }
}
