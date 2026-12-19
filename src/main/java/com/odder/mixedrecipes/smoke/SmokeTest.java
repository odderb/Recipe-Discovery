package com.odder.mixedrecipes.smoke;

import com.odder.mixedrecipes.MixedRecipes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Self-checking boot used by {@code scripts/smoke.ps1}. Only active when the JVM is started with
 * {@code -Dmixedrecipes.smoke=<client|server>} (the {@code smokeClient} / {@code smokeServer} Gradle runs).
 * <p>
 * Each side runs a few checks once the game is up, logs a single {@code [Smoke] PASS} or {@code [Smoke] FAIL} line,
 * then shuts the game down so the script can read the log.
 */
public final class SmokeTest {
    public static final String PROPERTY = "mixedrecipes.smoke";
    public static final String PREFIX = "[Smoke] ";

    private static final String MODE = System.getProperty(PROPERTY, "");
    private static boolean finished;

    private SmokeTest() {}

    public static boolean isEnabled() {
        return !MODE.isEmpty();
    }

    public static boolean isMode(String mode) {
        return MODE.equals(mode);
    }

    /** Seconds the game may run, once it has started ticking, before the test gives up. */
    static long timeoutSeconds() {
        return Long.getLong(PROPERTY + ".timeout", 180);
    }

    /** Records this JVM's pid so the script can kill a hung game. */
    public static void writePidFile() {
        try {
            Files.writeString(Path.of("smoke.pid"), Long.toString(ProcessHandle.current().pid()));
        } catch (IOException e) {
            MixedRecipes.LOGGER.warn(PREFIX + "Could not write smoke.pid", e);
        }
    }

    static void step(String message, Object... args) {
        MixedRecipes.LOGGER.info(PREFIX + message, args);
    }

    /** @return true the first time a result is recorded; later calls are ignored. */
    static boolean pass(String message, Object... args) {
        if (finished) return false;
        finished = true;
        MixedRecipes.LOGGER.info(PREFIX + "PASS: " + message, args);
        return true;
    }

    static boolean fail(String message, Object... args) {
        if (finished) return false;
        finished = true;
        MixedRecipes.LOGGER.error(PREFIX + "FAIL: " + message, args);
        return true;
    }

    static String since(long startNanos) {
        return String.format("%.2fs", (System.nanoTime() - startNanos) / 1e9);
    }
}
