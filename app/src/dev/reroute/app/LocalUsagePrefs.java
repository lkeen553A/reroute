package dev.reroute.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** Local terms acknowledgement and on-device trigger counter. Zero network access or telemetry. */
public final class LocalUsagePrefs {

    public static final int LEGAL_TERMS_VERSION = 2;
    public static final String TERMS_URL = AppUpdateManager.REPO_WEB_URL + "#readme";
    public static final String PRIVACY_URL = AppUpdateManager.REPO_WEB_URL + "#privacy--zero-telemetry";

    private static final String PREFS_NAME = "reroute_local_prefs";
    private static final String KEY_USAGE_TOTAL = "usage_triggers_total";
    private static final String KEY_USAGE_TODAY = "usage_triggers_today";
    private static final String KEY_USAGE_DAY = "usage_triggers_day";
    private static final String KEY_USAGE_LAST_TS = "usage_last_trigger_ts";
    private static final String KEY_LEGAL_ACCEPTED_VER = "legal_terms_accepted_ver";
    private static final String KEY_LEGAL_ACCEPTED_TS = "legal_terms_accepted_ts";

    private static final long TRIGGER_DEDUP_MS = 900L;
    private static final AtomicLong LAST_TRIGGER_ELAPSED = new AtomicLong(0L);
    private static final ExecutorService STATS_EXEC = Executors.newSingleThreadExecutor();

    private LocalUsagePrefs() {
    }

    public static boolean isLegalAccepted(Context context) {
        if (context == null) return false;
        try {
            return context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getInt(KEY_LEGAL_ACCEPTED_VER, 0) >= LEGAL_TERMS_VERSION;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void markLegalAccepted(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_LEGAL_ACCEPTED_VER, LEGAL_TERMS_VERSION)
                    .putLong(KEY_LEGAL_ACCEPTED_TS, System.currentTimeMillis() / 1000L)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    static void retireLegacyData(Context context) {
        // Fresh standalone package — nothing to migrate.
    }

    public static void recordTriggerAsync(Context context) {
        if (BuildFlavor.IS_LITE || context == null) return;
        long nowEl = SystemClock.elapsedRealtime();
        long prev = LAST_TRIGGER_ELAPSED.get();
        if (prev != 0L && (nowEl - prev) < TRIGGER_DEDUP_MS) return;
        if (!LAST_TRIGGER_ELAPSED.compareAndSet(prev, nowEl)) return;
        final Context appCtx = context.getApplicationContext();
        final long nowSec = System.currentTimeMillis() / 1000L;
        STATS_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    SharedPreferences sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    String today = formatLocalDay(nowSec * 1000L);
                    String savedDay = sp.getString(KEY_USAGE_DAY, "");
                    long total = sp.getLong(KEY_USAGE_TOTAL, 0L) + 1L;
                    int todayCnt = today.equals(savedDay) ? (sp.getInt(KEY_USAGE_TODAY, 0) + 1) : 1;
                    sp.edit()
                            .putLong(KEY_USAGE_TOTAL, total)
                            .putString(KEY_USAGE_DAY, today)
                            .putInt(KEY_USAGE_TODAY, todayCnt)
                            .putLong(KEY_USAGE_LAST_TS, nowSec)
                            .apply();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public static long getLifetimeTriggers(Context context) {
        if (context == null) return 0L;
        try {
            return context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(KEY_USAGE_TOTAL, 0L);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    public static int getTodayTriggers(Context context) {
        if (context == null) return 0;
        try {
            SharedPreferences sp = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String today = formatLocalDay(System.currentTimeMillis());
            if (!today.equals(sp.getString(KEY_USAGE_DAY, ""))) return 0;
            return sp.getInt(KEY_USAGE_TODAY, 0);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static String formatLocalDay(long epochMs) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
