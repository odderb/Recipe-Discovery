package com.odder.mixedrecipes.integrations.jei.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.gui.bookmarks.BookmarkList;
import mezz.jei.gui.bookmarks.IBookmark;
import mezz.jei.gui.overlay.bookmarks.BookmarkOverlay;
import mezz.jei.gui.overlay.elements.IElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = BookmarkOverlay.class, remap = false)
public class BookmarkOverlayMixin {
    // Dragging turns positions in this list into positions in the saved bookmarks, so it needs the hidden ones too.
    @WrapOperation(
            method = "createBookmarkDragTargets",
            at = @At(value = "INVOKE", target = "Lmezz/jei/gui/bookmarks/BookmarkList;getElements()Ljava/util/List;")
    )
    private List<IElement<?>> mixedrecipes$includeHidden(BookmarkList bookmarks, Operation<List<IElement<?>>> original) {
        return ((BookmarkListAccessor) bookmarks).mixedrecipes$getBookmarks().stream()
                .<IElement<?>>map(IBookmark::getElement)
                .toList();
    }
}
