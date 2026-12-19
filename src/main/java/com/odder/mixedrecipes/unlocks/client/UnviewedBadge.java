package com.odder.mixedrecipes.unlocks.client;

import com.odder.mixedrecipes.MixedRecipes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The star drawn over anything the player has unlocked but not viewed yet. */
public final class UnviewedBadge {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MixedRecipes.MODID, "textures/gui/highlight.png");

    private UnviewedBadge() {}

    /** Draws the badge over the 16x16 icon at the given position, above items but below tooltips. */
    public static void draw(GuiGraphics g, int x, int y) {
        float ticks = Minecraft.getInstance().gui.getGuiTicks() * 0.2f;
        float scaling = (float) Math.sin(ticks + x + y) * 0.001f;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        g.pose().scale(1.0f + scaling, 1.0f + scaling, 1.0f);
        g.blit(TEXTURE, x, y, 0, 0, 16, 16, 16, 16);
        g.pose().popPose();
    }
}
