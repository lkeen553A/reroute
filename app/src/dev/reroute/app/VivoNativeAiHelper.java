package dev.reroute.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Direct bridge to Vivo OriginOS native on-device AI services (100% offline / zero VPN):
 *  1) Opens Vivo Offline Large AI Models with a 120s Copilot
 *     interception pause so Reroute NEVER kicks the user out of model download/detail screens.
 *  2) Hands off any photo straight to Vivo Gallery's built-in NPU AI Eraser / Editor
 *     (powered locally by Vivo's offline AI object removal model without VPN).
 */
public final class VivoNativeAiHelper {

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final long OFFLINE_MODELS_PAUSE_MS = 120_000L;

    private VivoNativeAiHelper() {
    }

    /**
     * Opens Vivo's Offline Large AI Models / BlueAI screen while pausing Reroute's
     * Copilot interception for 2 minutes so every offline model subpage opens cleanly.
     */
    public static void openVivoOfflineModelsScreen(final Context context) {
        if (context == null) return;
        GeminiPowerService.pauseCopilotInterceptTemporarily(OFFLINE_MODELS_PAUSE_MS);

        // 1) Verified OriginOS 7 direct action for Offline Large AI Models (zero Shizuku/Root required)
        try {
            Intent offlineAi = new Intent("com.vivo.gallery.ACTION_OFFLINE_AI_SERVICE");
            offlineAi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(offlineAi);
            L10n.makeToast(context, "Opened \"AI Large Models\" (BlueLM intercept paused for 2 min)", Toast.LENGTH_LONG).show();
            return;
        } catch (Throwable ignored) {
        }

        final String[][] candidates = new String[][]{
                {"com.vivo.gallery", "com.android.gallery3d.vivo.OfflineAIServiceSettingActivity"},
                {"com.android.settings", "com.android.settings.Settings$JoviSettingsActivity"},
                {"com.vivo.ai.copilot", "com.vivo.ai.copilot.business.settings.activity.LargeModelSettingActivity"},
                {"com.vivo.aiengine", "com.vivo.aiengine.model.LocalModelActivity"},
                {"com.vivo.bluelm", "com.vivo.bluelm.MainActivity"}
        };
        for (String[] pair : candidates) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(pair[0], pair[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
                L10n.makeToast(context, "BlueLM intercept paused (2 min) — offline models are unlocked.", Toast.LENGTH_LONG).show();
                return;
            } catch (Throwable ignored) {
            }
        }

        // Try Shizuku shell lookup for the exact Large Models / BlueAI activity on the current OriginOS build
        if (ShizukuHelper.isBinderAlive() && ShizukuHelper.hasPermission()) {
            final Context appCtx = context.getApplicationContext();
            EXEC.execute(() -> {
                String cmd = "ACT=$(dumpsys package com.vivo.aiengine com.vivo.ai.copilot com.vivo.bluelm 2>/dev/null"
                        + " | grep -iE 'model|blueai|copilot.*setting' | grep -oE 'com\\.vivo\\.[a-zA-Z0-9_.]+/[a-zA-Z0-9_.$]+' | head -n 1);"
                        + " if [ -n \"$ACT\" ]; then am start -n \"$ACT\"; else am start -a android.settings.SETTINGS; fi";
                ShizukuHelper.exec(appCtx, cmd);
            });
            L10n.makeToast(context,
                    "BlueLM intercept paused (2 min). Open BlueAI -> AI Large Models.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        try {
            Intent i = new Intent(Settings.ACTION_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
            L10n.makeToast(context,
                    "BlueLM intercept paused (2 min). Open: BlueAI -> AI Large Models.",
                    Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Launches Vivo's native Gallery AI Editor / Eraser (NPU, zero VPN once offline model is installed).
     * If a Bitmap is provided, exports a lossless temp PNG via ScreenshotProvider and sends ACTION_EDIT
     * straight to com.vivo.gallery; otherwise opens Vivo Gallery directly.
     */
    public static void launchVivoNativeEraser(final Context context, final Bitmap photo) {
        if (context == null) return;
        GeminiPowerService.pauseCopilotInterceptTemporarily(30_000L);

        if (photo != null && !photo.isRecycled()) {
            try {
                File outFile = ScreenshotProvider.getScreenshotFile(context);
                File parent = outFile.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    photo.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.flush();
                }
                Uri uri = ScreenshotProvider.getScreenshotUri();
                // 1) Explicit OriginOS Gallery Photo Editor (FilterShowActivity -> NPU AI Eraser, zero resolver dialog)
                Intent directEdit = new Intent(Intent.ACTION_EDIT);
                directEdit.setComponent(new ComponentName(
                        "com.vivo.gallery", "com.vivo.photoeditormodule.FilterShowActivity"));
                directEdit.setDataAndType(uri, "image/png");
                directEdit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                try {
                    context.startActivity(directEdit);
                    L10n.makeToast(context, "Opened in Vivo Editor → AI Retouch. If it waits on cloud, toggle Airplane/network off for 5s to use offline NPU!", Toast.LENGTH_LONG).show();
                    return;
                } catch (Throwable ignored) {
                }

                Intent edit = new Intent(Intent.ACTION_EDIT);
                edit.setDataAndType(uri, "image/png");
                edit.setPackage("com.vivo.gallery");
                edit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                try {
                    context.startActivity(edit);
                    L10n.makeToast(context, "Opened in Vivo Editor (offline NPU AI Eraser without VPN)", Toast.LENGTH_SHORT).show();
                    return;
                } catch (Throwable ignored) {
                }

                // Fallback: VIEW in Vivo Gallery (user taps Edit -> AI Erase)
                Intent view = new Intent(Intent.ACTION_VIEW);
                view.setDataAndType(uri, "image/png");
                view.setPackage("com.vivo.gallery");
                view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    context.startActivity(view);
                    L10n.makeToast(context, "Opened in Vivo Gallery -> Edit -> AI Eraser", Toast.LENGTH_LONG).show();
                    return;
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage("com.vivo.gallery");
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launch);
                L10n.makeToast(context, "Open a photo -> Edit -> AI Eraser (offline NPU without VPN)", Toast.LENGTH_LONG).show();
                return;
            }
        } catch (Throwable ignored) {
        }
        L10n.makeToast(context, "Vivo Gallery (com.vivo.gallery) was not found on this device", Toast.LENGTH_SHORT).show();
    }
}
