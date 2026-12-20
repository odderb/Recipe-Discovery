package com.odder.mixedrecipes.integrations.jei.mixin;

import mezz.jei.gui.bookmarks.BookmarkList;
import mezz.jei.gui.bookmarks.IBookmark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = BookmarkList.class, remap = false)
public interface BookmarkListAccessor {
    @Accessor("bookmarksList")
    List<IBookmark> mixedrecipes$getBookmarks();
}
