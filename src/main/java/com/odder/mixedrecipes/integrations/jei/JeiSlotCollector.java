package com.odder.mixedrecipes.integrations.jei;

import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.gui.recipes.supplier.builder.IngredientSlotBuilder;
import mezz.jei.library.gui.recipes.supplier.builder.IngredientSupplierBuilder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Stands in for a recipe's layout to find out what goes in each slot, without building anything that can be drawn. */
final class JeiSlotCollector implements IRecipeLayoutBuilder {
    private record Slot(RecipeIngredientRole role, IngredientSlotBuilder builder) {}

    private final IIngredientManager ingredientManager;
    private final List<Slot> slots = new ArrayList<>();

    JeiSlotCollector(IIngredientManager ingredientManager) {
        this.ingredientManager = ingredientManager;
    }

    /** The alternatives of every non-empty slot with this role. */
    List<List<ITypedIngredient<?>>> slots(RecipeIngredientRole role) {
        List<List<ITypedIngredient<?>>> result = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.role != role) continue;

            List<ITypedIngredient<?>> alternatives = new ArrayList<>();
            for (ITypedIngredient<?> ingredient : slot.builder.getAllIngredients()) {
                // JEI uses null for "can be left empty".
                if (ingredient != null) alternatives.add(ingredient);
            }
            if (!alternatives.isEmpty()) result.add(alternatives);
        }
        return result;
    }

    @Override
    public IRecipeSlotBuilder addSlot(RecipeIngredientRole role) {
        // Before 19.57, JEI's own collector merges all slots with the same role, so every slot gets its own collector.
        IRecipeSlotBuilder slot = new IngredientSupplierBuilder(ingredientManager).addSlot(role);
        slots.add(new Slot(role, (IngredientSlotBuilder) slot));
        return slot;
    }

    @Override
    public IRecipeSlotBuilder addSlot(RecipeIngredientRole role, int x, int y) {
        return addSlot(role);
    }

    @SuppressWarnings("removal")
    @Override
    public IRecipeSlotBuilder addSlotToWidget(RecipeIngredientRole role, mezz.jei.api.gui.widgets.ISlottedWidgetFactory<?> widgetFactory) {
        return addSlot(role);
    }

    @Override
    public IIngredientAcceptor<?> addInvisibleIngredients(RecipeIngredientRole role) {
        return addSlot(role);
    }

    @Override
    public void moveRecipeTransferButton(int posX, int posY) {}

    @Override
    public void setShapeless() {}

    @Override
    public void setShapeless(int posX, int posY) {}

    @Override
    public void createFocusLink(IIngredientAcceptor<?>... slots) {}

    @Override
    public void createFocusLink(Collection<? extends IIngredientAcceptor<?>> slots) {}
}
