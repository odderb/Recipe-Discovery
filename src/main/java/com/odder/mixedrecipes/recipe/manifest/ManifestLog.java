package com.odder.mixedrecipes.recipe.manifest;

import java.util.Locale;

/**
 * Shared formatting for manifest exchange logs on both sides. Every line starts with {@link #PREFIX} so the
 * whole exchange can be followed with a single grep.
 */
public final class ManifestLog {
    public static final String PREFIX = "[Manifest] ";

    private ManifestLog() {}

    /** Seconds elapsed since {@code startNanos} (from {@link System#nanoTime()}), e.g. {@code "1.25s"}. */
    public static String since(long startNanos) {
        return String.format(Locale.ROOT, "%.2fs", (System.nanoTime() - startNanos) / 1_000_000_000.0);
    }

    public static String hash(long hash) {
        return Long.toHexString(hash);
    }
}
