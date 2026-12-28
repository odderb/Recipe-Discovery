package com.odder.mixedrecipes.integrations.jei;

import com.mojang.serialization.Codec;
import com.odder.mixedrecipes.unlocks.client.LockedRecipeHints;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.ICodecHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

/**
 * Stands in for a recipe's real category while the recipe is locked, showing only what it makes and the inputs the
 * player has already seen. Made for a single layout, since it remembers where it put things.
 * <p>
 * JEI sizes a whole page by its first recipe, so the card has to fit the space the real recipe would take.
 */
public final class LockedRecipeCategory<T> implements IRecipeCategory<T> {
    private static final int TEXT_COLOR = 0xFFFFFF;
    private static final int SLOT_SIZE = 18;
    private static final int MIN_LINE_HEIGHT = 7;
    private static final int MAX_LINE_HEIGHT = 11;

    private record Position(int x, int y) {}

    private final IRecipeCategory<T> delegate;

    private final List<Position> unknownInputs = new ArrayList<>();
    private Component outputs = Component.empty();
    private Component lockedLabel = LockedRecipeHints.lockedLabel();
    private Component overflow;
    private Position overflowPosition;
    private int textTop;
    private int lineHeight = MAX_LINE_HEIGHT;

    LockedRecipeCategory(IRecipeCategory<T> delegate) {
        this.delegate = delegate;
    }

    public IRecipeCategory<T> delegate() {
        return delegate;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
        IJeiRuntime runtime = JeiIntegration.runtime().orElse(null);
        if (runtime == null) return;

        IIngredientManager ingredients = runtime.getIngredientManager();
        JeiRecipeSlots slots = JeiRecipeSlots.read(runtime, delegate, recipe);
        outputs = LockedRecipeHints.outputsText(slots.outputs().stream().map(slot -> name(ingredients, slot.getFirst())));

        List<List<ITypedIngredient<?>>> inputs = distinct(ingredients, slots.inputs());
        Predicate<ItemStack> isRevealed = LockedRecipeHints.revealPredicate(Minecraft.getInstance().player);
        int discovered = (int) inputs.stream().filter(slot -> isRevealed(slot, isRevealed)).count();
        lockedLabel = LockedRecipeHints.lockedLabel(discovered, inputs.size());

        int columns = Math.max(1, getWidth() / SLOT_SIZE);
        int maxRows = Math.max(0, (getHeight() - 2 * MIN_LINE_HEIGHT) / SLOT_SIZE);
        int rows = Math.min(Math.ceilDiv(inputs.size(), columns), maxRows);
        int cells = Math.min(inputs.size(), rows * columns);
        // The last cell says how many are missing if they don't all fit.
        int shown = cells == inputs.size() ? cells : Math.max(0, cells - 1);

        lineHeight = Math.min(MAX_LINE_HEIGHT, (getHeight() - rows * SLOT_SIZE) / 2);
        textTop = (getHeight() - rows * SLOT_SIZE - 2 * lineHeight) / 2;
        int slotsTop = textTop + 2 * lineHeight;

        for (int i = 0; i < cells; i++) {
            int row = i / columns;
            int inRow = Math.min(columns, cells - row * columns);
            int x = (getWidth() - inRow * SLOT_SIZE) / 2 + (i % columns) * SLOT_SIZE + 1;
            int y = slotsTop + row * SLOT_SIZE + 1;

            if (i >= shown) {
                overflow = Component.literal("+" + (inputs.size() - shown));
                overflowPosition = new Position(x, y);
            } else if (isRevealed(inputs.get(i), isRevealed)) {
                builder.addInputSlot(x, y).setStandardSlotBackground().addTypedIngredients(inputs.get(i));
            } else {
                // Not a real slot, so there is no tooltip or lookup to give the item away.
                unknownInputs.add(new Position(x, y));
            }
        }
    }

    @Override
    public void draw(T recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics g, double mouseX, double mouseY) {
        drawLine(g, outputs, getWidth() / 2f, textTop, getWidth());
        drawLine(g, lockedLabel, getWidth() / 2f, textTop + lineHeight, getWidth());

        JeiIntegration.runtime().ifPresent(runtime -> {
            IDrawable background = runtime.getJeiHelpers().getGuiHelper().getSlotDrawable();
            for (Position slot : unknownInputs) {
                background.draw(g, slot.x - 1, slot.y - 1);
                g.blit(LockedRecipeHints.MISSING_ITEM_TEXTURE, slot.x, slot.y, 0, 0, 16, 16, 16, 16);
            }
        });

        if (overflow != null) {
            drawLine(g, overflow, overflowPosition.x + 8, overflowPosition.y + 4, 16);
        }
    }

    private static boolean isRevealed(List<ITypedIngredient<?>> slot, Predicate<ItemStack> isRevealed) {
        return slot.stream().flatMap(input -> input.getItemStack().stream()).anyMatch(isRevealed);
    }

    /** Draws centered text, shrunk if it's wider than the given space or taller than a line. */
    private void drawLine(GuiGraphics g, Component text, float centerX, float y, int maxWidth) {
        Font font = Minecraft.getInstance().font;
        int width = font.width(text);
        if (width == 0) return;

        float scale = Math.min(1f, Math.min((float) maxWidth / width, (float) lineHeight / font.lineHeight));
        g.pose().pushPose();
        g.pose().translate(centerX - width * scale / 2, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, TEXT_COLOR, true);
        g.pose().popPose();
    }

    private static <I> Component name(IIngredientManager ingredients, ITypedIngredient<I> ingredient) {
        return ingredient.getItemStack()
                .map(ItemStack::getHoverName)
                .orElseGet(() -> Component.literal(ingredients.getIngredientHelper(ingredient.getType()).getDisplayName(ingredient.getIngredient())));
    }

    /** Slots taking the same ingredients only need to be shown once. */
    private static List<List<ITypedIngredient<?>>> distinct(IIngredientManager ingredients, List<List<ITypedIngredient<?>>> slots) {
        Map<List<Object>, List<ITypedIngredient<?>>> distinct = new LinkedHashMap<>();
        for (var slot : slots) {
            List<Object> key = new ArrayList<>();
            for (ITypedIngredient<?> ingredient : slot) {
                key.add(uid(ingredients, ingredient));
            }
            distinct.putIfAbsent(key, slot);
        }
        return List.copyOf(distinct.values());
    }

    private static <I> Object uid(IIngredientManager ingredients, ITypedIngredient<I> ingredient) {
        return ingredients.getIngredientHelper(ingredient.getType()).getUid(ingredient, UidContext.Recipe);
    }

    @Override
    public RecipeType<T> getRecipeType() {
        return delegate.getRecipeType();
    }

    @Override
    public Component getTitle() {
        return delegate.getTitle();
    }

    @Override
    public int getWidth() {
        return delegate.getWidth();
    }

    @Override
    public int getHeight() {
        return delegate.getHeight();
    }

    @Nullable
    @Override
    public IDrawable getIcon() {
        return delegate.getIcon();
    }

    @Override
    public boolean isHandled(T recipe) {
        return delegate.isHandled(recipe);
    }

    @Nullable
    @Override
    public ResourceLocation getRegistryName(T recipe) {
        return delegate.getRegistryName(recipe);
    }

    @Override
    public List<ResourceLocation> getSourceRecipeIds(T recipe) {
        return delegate.getSourceRecipeIds(recipe);
    }

    @Override
    public Codec<T> getCodec(ICodecHelper codecHelper, IRecipeManager recipeManager) {
        return delegate.getCodec(codecHelper, recipeManager);
    }

    @Override
    public boolean needsRecipeBorder() {
        return delegate.needsRecipeBorder();
    }
}
