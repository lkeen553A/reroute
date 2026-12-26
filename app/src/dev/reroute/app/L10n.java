package dev.reroute.app;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.widget.Toast;

/**
 * English-only localization helper kept for clean call-site compatibility.
 * All UI strings in Reroute are authored directly in natural English.
 */
public final class L10n {
    public static final String LANG_EN = "en";

    private L10n() {}

    public static void init(Context ctx) {
    }

    public static String getLanguage(Context ctx) {
        return LANG_EN;
    }

    public static void setLanguage(Context ctx, String lang) {
    }

    public static boolean isEnglish() {
        return true;
    }

    public static String tr(String s) {
        return s;
    }

    public static String pick(String unused, String en) {
        return en;
    }

    public static void skip(View v) {
    }

    public static boolean isSkipped(View v) {
        return false;
    }

    public static void attach(View root) {
    }

    public static void attachDialog(Dialog dialog) {
    }

    public static <T extends Dialog> T show(T dialog) {
        if (dialog == null) return null;
        dialog.show();
        return dialog;
    }

    public static Toast makeToast(Context ctx, CharSequence text, int duration) {
        return Toast.makeText(ctx, text, duration);
    }

    public static Toast makeToast(Context ctx, int resId, int duration) {
        return Toast.makeText(ctx, resId, duration);
    }

    public static void translateTree(View v) {
    }
}
