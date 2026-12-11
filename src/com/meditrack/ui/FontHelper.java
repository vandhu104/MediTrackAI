package com.meditrack.ui;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Resolves stylish installed system fonts with graceful fallbacks.
 */
public final class FontHelper {
    private static final Set<String> AVAILABLE_FONTS = new HashSet<>(
            Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

    private FontHelper() {
    }

    private static String pickFirst(String... candidates) {
        for (String name : candidates) {
            if (AVAILABLE_FONTS.contains(name)) {
                return name;
            }
        }
        return Font.SANS_SERIF;
    }

    public static Font titleFont(int style, float size) {
        String family = pickFirst("Bahnschrift", "Segoe UI Semibold", "Segoe UI", "Trebuchet MS", "Arial");
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }

    public static Font stylishCreditFont(int style, float size) {
        String family = pickFirst("Gabriola", "Segoe Script", "Lucida Calligraphy", "Palatino Linotype", "Georgia");
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }

    public static Font uiFont(int style, float size) {
        String family = pickFirst("Segoe UI", "Trebuchet MS", "Arial");
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }

    public static Font monoFont(int style, float size) {
        String family = pickFirst("Cascadia Mono", "Consolas", "Courier New", Font.MONOSPACED);
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }
}
