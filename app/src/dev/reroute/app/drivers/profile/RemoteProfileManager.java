package dev.reroute.app.drivers.profile;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import dev.reroute.app.BootReceiver;
import dev.reroute.app.drivers.DeviceFingerprint;
import dev.reroute.app.drivers.OemDriverRegistry;
import dev.reroute.app.drivers.OemInterceptionDriver;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local-only OEM Profiles loader with atomic cache persistence, 100% offline bundled asset,
 * and live Hot-Reload directly into OemDriverRegistry without background telemetry or external servers.
 */
public final class RemoteProfileManager {

    private static final String TAG = "RemoteProfileManager";
    public static final String BUNDLED_ASSET_NAME = "oem_profiles_v1.json";

    private static final String CACHE_FILE_NAME = "oem_profiles_v1.cache.json";
    private static final String CACHE_TMP_NAME = "oem_profiles_v1.cache.tmp";
    private static final long SYNC_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final int MAX_PROFILE_BYTES = 256 * 1024;

    public static long computeFailureBackoffMs(int failStreak) {
        if (failStreak <= 0) return 0L;
        if (failStreak == 1) return 15L * 60L * 1000L;
        if (failStreak == 2) return 45L * 60L * 1000L;
        if (failStreak == 3) return 2L * 60L * 60L * 1000L;
        return SYNC_INTERVAL_MS;
    }

    public static boolean shouldSkipSync(boolean forceManual, long nowMs, long lastSyncMs, long lastFailMs, int failStreak) {
        if (forceManual) return false;
        if (lastSyncMs > 0L && (nowMs - lastSyncMs) < SYNC_INTERVAL_MS) return true;
        long backoffMs = computeFailureBackoffMs(failStreak);
        return failStreak > 0 && lastFailMs > 0L && (nowMs - lastFailMs) < backoffMs;
    }

    public static boolean shouldPreferCachedOverBundled(String cachedVersion, String bundledVersion) {
        if (cachedVersion == null || cachedVersion.trim().isEmpty()) return false;
        if (bundledVersion == null || bundledVersion.trim().isEmpty()) return true;
        return ProfileMerger.compareVersionStrings(cachedVersion, bundledVersion) >= 0;
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static volatile Handler mainHandler;

    private static Handler getMainHandler() {
        Handler h = mainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            mainHandler = h;
        }
        return h;
    }

    public interface SyncCallback {
        void onComplete(boolean updated, EffectiveDriverConfig activeConfig, String statusNote);
    }

    private RemoteProfileManager() {
    }

    public static File getCacheFile(Context context) {
        return new File(context.getApplicationContext().getFilesDir(), CACHE_FILE_NAME);
    }

    public static EffectiveDriverConfig loadBestLocalConfig(
            Context context,
            OemInterceptionDriver driver,
            DeviceFingerprint fp
    ) {
        if (context == null || driver == null) {
            return EffectiveDriverConfig.fromDefaultsOnly(
                    driver != null ? driver.getDriverId() : "generic",
                    driver != null ? driver.getDefaultProfileSection() : null
            );
        }
        Context appCtx = context.getApplicationContext();

        EffectiveDriverConfig cachedCfg = null;
        File cache = BootReceiver.isUserStorageUnlocked(appCtx) ? getCacheFile(appCtx) : null;
        if (cache != null && cache.exists() && cache.length() > 0L && cache.length() <= MAX_PROFILE_BYTES) {
            String cachedJson = readFileUtf8(cache);
            if (cachedJson != null) {
                try {
                    ProfileMerger.parseAndValidateRoot(cachedJson);
                    cachedCfg = ProfileMerger.merge(
                            cachedJson, "local", driver.getDriverId(),
                            driver.getDefaultProfileSection(), fp
                    );
                } catch (Throwable corrupt) {
                    try { cache.delete(); } catch (Throwable ignored) {}
                }
            }
        }

        EffectiveDriverConfig bundledCfg = null;
        String bundled = readBundledAssetUtf8(appCtx);
        if (bundled != null) {
            try {
                ProfileMerger.parseAndValidateRoot(bundled);
                bundledCfg = ProfileMerger.merge(
                        bundled, "bundled", driver.getDriverId(),
                        driver.getDefaultProfileSection(), fp
                );
            } catch (Throwable ignored) {
            }
        }

        if (cachedCfg != null && (bundledCfg == null
                || shouldPreferCachedOverBundled(cachedCfg.profileVersion, bundledCfg.profileVersion))) {
            return cachedCfg;
        }
        if (bundledCfg != null) {
            return bundledCfg;
        }
        return EffectiveDriverConfig.fromDefaultsOnly(driver.getDriverId(), driver.getDefaultProfileSection());
    }

    public static void hydrateLocalConfigAsync(final Context context) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    DeviceFingerprint fullFp = DeviceFingerprint.fromAndroidFull(appCtx);
                    OemDriverRegistry.ResolutionResult res = OemDriverRegistry.resolve(fullFp);
                    EffectiveDriverConfig cfg = loadBestLocalConfig(appCtx, res.driver, fullFp);
                    OemDriverRegistry.applyInitialHydratedState(res, cfg);
                    Log.i(TAG, "Hydrated bundled OEM profile: v" + cfg.profileVersion
                            + " (" + cfg.source + "), driver=" + cfg.driverId);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public static EffectiveDriverConfig hotReloadFromStorage(Context context) {
        if (context == null) return null;
        Context appCtx = context.getApplicationContext();
        OemDriverRegistry.ResolutionResult res = OemDriverRegistry.ensureInitialized(appCtx);
        EffectiveDriverConfig cfg = loadBestLocalConfig(appCtx, res.driver, res.fingerprint);
        OemDriverRegistry.applyProfileConfig(cfg);
        return cfg;
    }

    public static boolean installAndHotReloadJson(Context context, String rawJson) {
        if (context == null || rawJson == null || rawJson.length() > MAX_PROFILE_BYTES) {
            return false;
        }
        try {
            ProfileMerger.parseAndValidateRoot(rawJson);
        } catch (Throwable invalid) {
            return false;
        }
        Context appCtx = context.getApplicationContext();
        if (!writeAtomicCache(appCtx, rawJson)) {
            return false;
        }
        hotReloadFromStorage(appCtx);
        return true;
    }

    public static EffectiveDriverConfig resetToBundledDefaults(Context context) {
        if (context == null) return null;
        Context appCtx = context.getApplicationContext();
        try {
            File cache = getCacheFile(appCtx);
            if (cache.exists()) cache.delete();
            File tmp = new File(appCtx.getFilesDir(), CACHE_TMP_NAME);
            if (tmp.exists()) tmp.delete();
        } catch (Throwable ignored) {
        }
        return hotReloadFromStorage(appCtx);
    }

    public static void resetToBundledDefaultsAsync(final Context context, final SyncCallback callback) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                EffectiveDriverConfig reset = resetToBundledDefaults(appCtx);
                postCallback(callback, true, reset,
                        "Reset to bundled profile v" + (reset != null ? reset.profileVersion : "1.2"));
            }
        });
    }

    /** Offline-only profile reload — makes zero network requests. */
    public static void syncIfDueAsync(final Context context, final boolean forceManual, final SyncCallback callback) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                EffectiveDriverConfig cfg = hotReloadFromStorage(appCtx);
                postCallback(callback, false, cfg,
                        "Bundled offline profile v" + (cfg != null ? cfg.profileVersion : "1.2"));
            }
        });
    }

    private static boolean writeAtomicCache(Context appCtx, String content) {
        File dir = appCtx.getFilesDir();
        File tmp = new File(dir, CACHE_TMP_NAME);
        File target = new File(dir, CACHE_FILE_NAME);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp, false);
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.getFD().sync();
            fos.close();
            fos = null;
            Files.move(tmp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Throwable ignored) {
            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored2) {}
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readBundledAssetUtf8(Context appCtx) {
        InputStream is = null;
        try {
            is = appCtx.getAssets().open(BUNDLED_ASSET_NAME);
            return readStreamLimitedUtf8(is, MAX_PROFILE_BYTES);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (is != null) {
                try { is.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readFileUtf8(File f) {
        InputStream is = null;
        try {
            is = new FileInputStream(f);
            return readStreamLimitedUtf8(is, MAX_PROFILE_BYTES);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (is != null) {
                try { is.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readStreamLimitedUtf8(InputStream is, int maxBytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        char[] buf = new char[4096];
        int total = 0;
        int n;
        while ((n = r.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) return null;
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static void postCallback(final SyncCallback cb, final boolean updated,
                                     final EffectiveDriverConfig cfg, final String note) {
        if (cb == null) return;
        getMainHandler().post(new Runnable() {
            @Override
            public void run() {
                cb.onComplete(updated, cfg, note);
            }
        });
    }
}
