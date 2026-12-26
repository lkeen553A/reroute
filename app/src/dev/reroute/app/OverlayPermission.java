package dev.reroute.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

/** Recheck the system grant, including after a cancelled or unsuccessful OEM settings visit. */
final class OverlayPermission {
    static final String TITLE = "Floating windows";
    static final String GRANT = "Grant permission";

    private OverlayPermission() {}

    static boolean granted(Context context) {
        try {
            return Settings.canDrawOverlays(context);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    static String guidance(boolean originOs) {
        return originOs
                ? "Without this permission, the vivo assistant may stay on the lock screen after “Hi Jovi”. Turn on Reroute under Floating windows (悬浮窗)."
                : "Without this permission, the assistant may fail to open on the lock screen. Allow Reroute to display over other apps.";
    }

    static void openSettings(Activity activity) {
        Uri app = Uri.fromParts("package", activity.getPackageName(), null);
        // Android may open the list instead of the app page, even with a package URI.
        if (open(activity, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, app))) return;
        if (RomProfile.isOriginOs(activity) && open(activity,
                new Intent("com.iqoo.secure.FLOATWINDOWMANAGER").setPackage("com.vivo.permissionmanager"))) return;
        if (open(activity, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))) return;
        open(activity, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app));
        L10n.makeToast(activity, "In Settings, find Floating windows or Display over other apps and select Reroute.",
                Toast.LENGTH_LONG).show();
    }

    private static boolean open(Activity activity, Intent intent) {
        try {
            activity.startActivity(intent);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
