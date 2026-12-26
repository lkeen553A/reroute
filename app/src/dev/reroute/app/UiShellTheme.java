package dev.reroute.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Unified UI Shell Theme Engine:
 *  - "auto"    -> Obsidian Emerald on OriginOS, Deep Jade on ColorOS
 *  - "classic" -> Graphite Carbon minimal cockpit
 *  - "origin7" -> Obsidian Emerald Bento shell
 *  - "color17" -> Deep Jade Luminous shell
 */
public final class UiShellTheme {

    public static final String PREF_UI_SHELL_MODE = "ui_shell_mode";

    public static final String MODE_AUTO = "auto";
    public static final String MODE_CLASSIC = "classic";
    public static final String MODE_ORIGIN7 = "origin7";
    public static final String MODE_COLOR17 = "color17";

    public static final int RESOLVED_CLASSIC = 0;
    public static final int RESOLVED_ORIGIN7 = 1;
    public static final int RESOLVED_COLOR17 = 2;

    private UiShellTheme() {
    }

    public static String getSavedMode(Context context) {
        if (context == null) return MODE_AUTO;
        try {
            SharedPreferences sp = GeminiPowerService.getPrefs(context);
            String raw = sp.getString(PREF_UI_SHELL_MODE, MODE_AUTO);
            if (MODE_CLASSIC.equals(raw) || MODE_ORIGIN7.equals(raw) || MODE_COLOR17.equals(raw) || MODE_AUTO.equals(raw)) {
                return raw;
            }
        } catch (Throwable ignored) {
        }
        return MODE_AUTO;
    }

    public static void setSavedMode(Context context, String mode) {
        if (context == null) return;
        String safe = (MODE_CLASSIC.equals(mode) || MODE_ORIGIN7.equals(mode) || MODE_COLOR17.equals(mode))
                ? mode
                : MODE_AUTO;
        try {
            GeminiPowerService.getPrefs(context).edit().putString(PREF_UI_SHELL_MODE, safe).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int resolveEffectiveStyle(Context context) {
        return resolveStyleForMode(context, getSavedMode(context));
    }

    public static int resolveStyleForMode(Context context, String mode) {
        if (MODE_CLASSIC.equals(mode)) return RESOLVED_CLASSIC;
        if (MODE_ORIGIN7.equals(mode)) return RESOLVED_ORIGIN7;
        if (MODE_COLOR17.equals(mode)) return RESOLVED_COLOR17;
        return (context != null && RomProfile.isColorOs(context))
                ? RESOLVED_COLOR17
                : RESOLVED_ORIGIN7;
    }

    public static boolean isClassic(Context context) {
        return resolveEffectiveStyle(context) == RESOLVED_CLASSIC;
    }

    public static boolean isModern(Context context) {
        return resolveEffectiveStyle(context) != RESOLVED_CLASSIC;
    }

    public static String getDisplayNameForMode(String mode) {
        if (MODE_CLASSIC.equals(mode)) return "Carbon";
        if (MODE_ORIGIN7.equals(mode)) return "Obsidian";
        if (MODE_COLOR17.equals(mode)) return "Jade";
        return "Auto";
    }

    public static String getShortHeaderBadge(int resolvedStyle) {
        if (resolvedStyle == RESOLVED_COLOR17) return "Jade";
        if (resolvedStyle == RESOLVED_ORIGIN7) return "Obsidian";
        return "Carbon";
    }

    public static String getFullDesignLabel(int resolvedStyle) {
        if (resolvedStyle == RESOLVED_COLOR17) return "Deep Jade";
        if (resolvedStyle == RESOLVED_ORIGIN7) return "Obsidian Emerald";
        return "Carbon Minimal";
    }
}
