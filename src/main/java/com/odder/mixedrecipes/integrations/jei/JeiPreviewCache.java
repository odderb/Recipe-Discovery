package com.odder.mixedrecipes.integrations.jei;

/** A recipe bookmark's cached tooltip previews, which JEI 19.42 started storing differently. */
public interface JeiPreviewCache {
    void mixedrecipes$clearPreviews();
}
