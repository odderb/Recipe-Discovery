package com.odder.mixedrecipes.integrations.jei;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Picks the mixins that fit the installed JEI version, for the few places where JEI 19.27 to 19.76 differ too much for
 * one mixin. Looks at the target class itself rather than at JEI's version number.
 */
public final class JeiMixinPlugin implements IMixinConfigPlugin {
    private static final String BOOKMARK_DESC_PREFIX = "(Lmezz/jei/gui/bookmarks/IBookmark;)";
    private static final String SCREEN_DESC_PREFIX = "(Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        ClassNode target = find(targetClassName);
        if (target == null) return false;

        return switch (mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1)) {
            // Up to 19.56, dragging doesn't depend on positions in the list.
            case "BookmarkOverlayMixin" -> hasMethod(target, "createBookmarkDragTargets", BOOKMARK_DESC_PREFIX, "");
            case "IngredientGridDirtyMixin" -> hasField(target, "layoutDirty");
            case "IngredientGridAnchorMixin" -> !hasField(target, "layoutDirty") && hasMethod(target, "getPageAnchorElement", "()", "");
            case "IngredientGridDirectMixin" -> hasMethod(target, "updateLayout", "(Z)V", "");
            case "RecipeBookmarkElementFieldsMixin" -> hasField(target, "previewTooltipComponent");
            case "RecipeBookmarkElementMapMixin" -> !hasField(target, "previewTooltipComponent");
            // Moved from RecipeTransferUtil to RecipeTransferService in 19.52 and to RecipeTransferManager in 19.76.
            case "RecipeTransferMixin" -> hasMethod(target, "transferRecipe", SCREEN_DESC_PREFIX, "ZZ)Ljava/util/Optional;");
            case "RecipeTransferUtilMixin" -> hasMethod(target, "transferRecipe", "(", "ZZ)Ljava/util/Optional;");
            default -> true;
        };
    }

    private static ClassNode find(String className) {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(className);
        } catch (ClassNotFoundException | IOException e) {
            return null;
        }
    }

    private static boolean hasField(ClassNode target, String name) {
        return target.fields.stream().anyMatch(field -> field.name.equals(name));
    }

    private static boolean hasMethod(ClassNode target, String name, String descPrefix, String descSuffix) {
        return target.methods.stream().anyMatch(method ->
                method.name.equals(name) && method.desc.startsWith(descPrefix) && method.desc.endsWith(descSuffix));
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
