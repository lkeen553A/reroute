package dev.reroute.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;

/**
 * Background OTA Update Notification Engine for OriginOS & ColorOS.
 */
public final class UpdateNotificationHelper {

    public static final String CHANNEL_ID = "reroute_ota_alerts_v1";
    public static final int NOTIF_ID = 38091;
    public static final int TEST_NOTIF_ID = 38092;

    private static final String PREFS_NAME = "reroute_update_notif_prefs";
    private static final String KEY_LAST_NOTIF_TS = "last_notif_ts";
    private static final String KEY_LAST_NOTIF_CODE = "last_notif_code";
    private static final String KEY_LAST_POPUP_TS = "last_popup_ts";
    private static final String KEY_LAST_POPUP_CODE = "last_popup_code";

    private static final long RENOTIFY_INTERVAL_MS = 2L * 60L * 60L * 1000L;
    private static final long ALARM_INTERVAL_MS = 12L * 60L * 60L * 1000L;
    private static final long JOB_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    private UpdateNotificationHelper() {
    }

    public static boolean hasNotificationPermission(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            if (context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled()) return false;
            if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = nm.getNotificationChannel(CHANNEL_ID);
                if (ch != null && ch.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                    return false;
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean hasRuntimeNotificationPermission(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static String getNotificationBlockReason(Context context) {
        if (context == null) return "Context unavailable";
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            return "Notification permission is not granted (Android 13+)";
        }
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled()) {
                return "Notifications for Reroute are disabled in system settings";
            }
            if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = nm.getNotificationChannel(CHANNEL_ID);
                if (ch != null) {
                    if (ch.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                        return "\"Reroute Updates\" channel is disabled in system settings";
                    }
                    if (ch.getImportance() < NotificationManager.IMPORTANCE_DEFAULT) {
                        return "Update channel is set to silent (no banner)";
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void openNotificationSettings(Context context) {
        if (context == null) return;
        try {
            Intent intent = new Intent();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
            } else {
                intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + context.getPackageName()));
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    public static void ensureChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) return;
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Reroute Updates",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("Alerts when a new Reroute release is published on GitHub");
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0L, 180L, 90L, 220L});
            ch.enableLights(true);
            ch.setLightColor(Color.rgb(16, 185, 129));
            ch.setShowBadge(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            try {
                Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                AudioAttributes aa = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                ch.setSound(sound, aa);
            } catch (Throwable ignored) {
            }
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {
        }
    }

    public static void cancelUpdateNotification(Context context) {
        if (context == null) return;
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIF_ID);
        } catch (Throwable ignored) {
        }
    }

    public static boolean shouldAutoOpenInAppPopup(Context context, long remoteCode) {
        if (!AppUpdateManager.isAutoCheckEnabled(context) || remoteCode <= 0L) return false;
        if (AppUpdateManager.isVersionSkipped(context, remoteCode)) return false;
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            long lastCode = sp.getLong(KEY_LAST_POPUP_CODE, 0L);
            long lastTs = sp.getLong(KEY_LAST_POPUP_TS, 0L);
            long now = System.currentTimeMillis();
            return remoteCode > lastCode || (now - lastTs) >= RENOTIFY_INTERVAL_MS;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void markInAppPopupShown(Context context, long remoteCode) {
        if (context == null) return;
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_POPUP_CODE, remoteCode)
                    .putLong(KEY_LAST_POPUP_TS, System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean sendTestNotification(Context context) {
        if (context == null) return false;
        Context appCtx = context.getApplicationContext();
        if (!hasNotificationPermission(appCtx)) return false;
        ensureChannel(appCtx);
        try {
            NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return false;

            Intent openIntent = new Intent(appCtx, InfoActivity.class);
            openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(appCtx, 38102, openIntent, piFlags);

            Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? new Notification.Builder(appCtx, CHANNEL_ID)
                    : new Notification.Builder(appCtx);
            b.setSmallIcon(R.drawable.ic_qs_gemini)
                    .setColor(0xFF10B981)
                    .setContentTitle("Update notifications are working ✓")
                    .setContentText("You will receive an alert like this whenever a new Reroute release is out.")
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "Background update checks are active via JobScheduler. Your device will alert you when a new GitHub Release is available."))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setWhen(System.currentTimeMillis())
                    .setShowWhen(true)
                    .setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
            nm.notify(TEST_NOTIF_ID, b.build());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void showUpdateNotification(Context context, AppUpdateManager.UpdateInfo info, boolean forceBuzz) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        if (info == null || !info.updateAvailable) {
            cancelUpdateNotification(appCtx);
            return;
        }
        if (!AppUpdateManager.isAutoCheckEnabled(appCtx) || !hasNotificationPermission(appCtx)) return;

        final SharedPreferences sp;
        try {
            sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        } catch (Throwable ignored) {
            return;
        }
        long lastCode = sp.getLong(KEY_LAST_NOTIF_CODE, 0L);
        long lastTs = sp.getLong(KEY_LAST_NOTIF_TS, 0L);
        long now = System.currentTimeMillis();
        boolean isNewerRelease = info.remoteVersionCode > lastCode;
        boolean renotifyDue = (now - lastTs) >= RENOTIFY_INTERVAL_MS;

        if (!forceBuzz && !isNewerRelease && !renotifyDue) return;

        ensureChannel(appCtx);

        try {
            NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String ver = !TextUtils.isEmpty(info.shortVersion) ? info.shortVersion : info.remoteVersionName;
            String cur = AppUpdateManager.getShortCurrentVersion(appCtx);

            Intent openIntent = new Intent(appCtx, InfoActivity.class);
            openIntent.putExtra(InfoActivity.EXTRA_OPEN_UPDATE_DIALOG, true);
            openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent contentPi = PendingIntent.getActivity(appCtx, 38101, openIntent, piFlags);

            String title = "Reroute v" + ver + " available";
            String shortBody = "New release v" + ver + " (installed: v" + cur + "). Tap to download and install.";
            String fullBody = shortBody;
            if (!TextUtils.isEmpty(info.changelog)) {
                String notes = info.changelog.trim();
                if (notes.length() > 360) notes = notes.substring(0, 357) + "...";
                fullBody = shortBody + "\n\n" + notes;
            }

            Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? new Notification.Builder(appCtx, CHANNEL_ID)
                    : new Notification.Builder(appCtx);

            b.setSmallIcon(R.drawable.ic_qs_gemini)
                    .setColor(0xFF10B981)
                    .setContentTitle(title)
                    .setContentText(shortBody)
                    .setStyle(new Notification.BigTextStyle().bigText(fullBody).setBigContentTitle(title))
                    .setContentIntent(contentPi)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(false)
                    .setCategory(Notification.CATEGORY_RECOMMENDATION)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setWhen(now)
                    .setShowWhen(true)
                    .setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);

            Notification.Action updateAction = new Notification.Action.Builder(
                    R.drawable.ic_qs_gemini,
                    "Update now",
                    contentPi
            ).build();
            b.addAction(updateAction);

            nm.cancel(NOTIF_ID);
            nm.notify(NOTIF_ID, b.build());

            sp.edit()
                    .putLong(KEY_LAST_NOTIF_CODE, info.remoteVersionCode)
                    .putLong(KEY_LAST_NOTIF_TS, now)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static void checkAndNotifyInBackground(Context context, boolean forceNetwork) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        if (!GeminiPowerService.isMasterEnabled(appCtx)
                || !AppUpdateManager.isAutoCheckEnabled(appCtx)
                || !LocalUsagePrefs.isLegalAccepted(appCtx)) {
            return;
        }
        AppUpdateManager.checkForUpdates(appCtx, forceNetwork, new AppUpdateManager.CheckCallback() {
            @Override
            public void onResult(boolean ok, AppUpdateManager.UpdateInfo info, String errorMessage) {
                if (!ok || info == null) return;
                if (info.updateAvailable) showUpdateNotification(appCtx, info, false);
                else cancelUpdateNotification(appCtx);
            }
        });
    }

    static void cancelScheduledChecks(Context context) {
        cancelUpdateNotification(context);
        try {
            JobScheduler jobs = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (jobs != null) jobs.cancel(UpdateCheckJobService.JOB_ID);
        } catch (RuntimeException ignored) {}
        try {
            PendingIntent pending = PendingIntent.getBroadcast(context, 38109,
                    new Intent(context, UpdateAlarmReceiver.class),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pending != null) {
                AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                if (alarms != null) alarms.cancel(pending);
                pending.cancel();
            }
        } catch (RuntimeException ignored) {}
    }

    public static void schedulePeriodicAlarm(Context context) {
        if (!AppUpdateManager.isAutoCheckEnabled(context)) {
            if (context != null) cancelScheduledChecks(context);
            return;
        }
        Context appCtx = context.getApplicationContext();

        try {
            JobScheduler js = (JobScheduler) appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) {
                JobInfo existing = js.getPendingJob(UpdateCheckJobService.JOB_ID);
                if (existing == null || existing.getIntervalMillis() < JOB_INTERVAL_MS) {
                    JobInfo job = new JobInfo.Builder(
                            UpdateCheckJobService.JOB_ID,
                            new ComponentName(appCtx, UpdateCheckJobService.class)
                    )
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setRequiresBatteryNotLow(true)
                            .setPeriodic(JOB_INTERVAL_MS, 60L * 60L * 1000L)
                            .setPersisted(true)
                            .build();
                    js.schedule(job);
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            Intent intent = new Intent(appCtx, UpdateAlarmReceiver.class);
            int checkFlags = PendingIntent.FLAG_NO_CREATE;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) checkFlags |= PendingIntent.FLAG_IMMUTABLE;
            if (PendingIntent.getBroadcast(appCtx, 38109, intent, checkFlags) == null) {
                scheduleNextAlarm(appCtx, ALARM_INTERVAL_MS);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void scheduleNextAlarm(Context context, long delayMs) {
        if (!AppUpdateManager.isAutoCheckEnabled(context)) return;
        Context appCtx = context.getApplicationContext();
        try {
            AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent(appCtx, UpdateAlarmReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(appCtx, 38109, intent, flags);
            long triggerAt = SystemClock.elapsedRealtime() + Math.max(60L * 60L * 1000L, delayMs);
            am.set(AlarmManager.ELAPSED_REALTIME, triggerAt, pi);
        } catch (Throwable ignored) {
        }
    }
}
