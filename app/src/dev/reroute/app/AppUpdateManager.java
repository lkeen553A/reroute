package dev.reroute.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Zero-dependency HTTPS Auto-Update Engine backed by GitHub Releases.
 * Primary source: lightweight static release manifest on GitHub Releases CDN
 * (update-lite.json / update-full.json, no 60 req/hr API rate limit, max 1 auto-check per 24h).
 * Fallback: https://api.github.com/repos/${GITHUB_REPO}/releases/latest.
 * Normalizes tag_name (stripping leading "v"), compares against the installed version,
 * verifies SHA-256, and hands off the verified APK to Reroute Installer.
 */
public final class AppUpdateManager {

    /** Public GitHub repository slug ("owner/repo") for official Releases checks. */
    public static final String GITHUB_REPO = "lkeen553A/reroute";
    public static final String REPO_WEB_URL = "https://github.com/" + GITHUB_REPO;
    public static final String RELEASES_URL = REPO_WEB_URL + "/releases";
    public static final String STATIC_MANIFEST_LITE_URL = REPO_WEB_URL + "/releases/latest/download/update-lite.json";
    public static final String STATIC_MANIFEST_FULL_URL = REPO_WEB_URL + "/releases/latest/download/update-full.json";
    public static final String MANIFEST_URL = "https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest";

    private static final String PREFS_NAME = "reroute_update_prefs";
    public static final String PREF_AUTO_CHECK = "pref_auto_check_updates";

    private static final String KEY_LAST_CHECK_TS = "last_check_ts";
    private static final String KEY_CACHED_CODE = "cached_ver_code";
    private static final String KEY_CACHED_NAME = "cached_ver_name";
    private static final String KEY_CACHED_SHORT = "cached_short_ver";
    private static final String KEY_CACHED_URL = "cached_apk_url";
    private static final String KEY_CACHED_SIZE = "cached_apk_size";
    private static final String KEY_CACHED_SHA256 = "cached_sha256";
    private static final String KEY_CACHED_DATE = "cached_date";
    private static final String KEY_CACHED_NOTES = "cached_changelog";
    private static final String KEY_SKIPPED_POPUP_CODE = "skipped_popup_ver_code";

    private static final long AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L; // once per 24h for background checks
    private static final long UI_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;   // passive UI resume uses 24h cache; manual check is instant
    private static final int MAX_MANIFEST_CHARS = 512 * 1024;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile Handler mainHandler;

    private static Handler mainHandler() {
        Handler h = mainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            mainHandler = h;
        }
        return h;
    }

    private static final String UPDATE_USER_AGENT = "Reroute-Updater/1.0";

    public static class UpdateInfo {
        public long currentVersionCode;
        public String currentVersionName;
        public long remoteVersionCode;
        public String remoteVersionName;
        public String shortVersion;
        public String apkUrl;
        public long apkSizeBytes;
        public String sha256;
        public String releasedAt;
        public String changelog;
        public boolean updateAvailable;
    }

    public interface CheckCallback {
        void onResult(boolean ok, UpdateInfo info, String errorMessage);
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes, String statusText);
        void onComplete(boolean ok, String errorMessage);
    }

    private AppUpdateManager() {
    }

    public static boolean isRepoConfigured() {
        return !GITHUB_REPO.contains("TODO_") && GITHUB_REPO.contains("/");
    }

    /** Strips a leading "v" or "V" prefix and optional build suffix from a version/tag string. */
    public static String normalizeVersionTag(String tag) {
        if (tag == null) return "";
        String s = tag.trim();
        while (!s.isEmpty() && (s.charAt(0) == 'v' || s.charAt(0) == 'V')) {
            s = s.substring(1).trim();
        }
        int dash = s.indexOf('-');
        if (dash > 0) {
            s = s.substring(0, dash).trim();
        }
        return s;
    }

    /** Compares two semantic version strings (e.g. "1.2.10" vs "1.2.2"). Returns >0 if a > b. */
    public static int compareVersions(String a, String b) {
        String na = normalizeVersionTag(a);
        String nb = normalizeVersionTag(b);
        if (na.isEmpty() && nb.isEmpty()) return 0;
        if (na.isEmpty()) return -1;
        if (nb.isEmpty()) return 1;
        String[] pa = na.split("\\.");
        String[] pb = nb.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? parseLeadingInt(pa[i]) : 0;
            int vb = i < pb.length ? parseLeadingInt(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    /** Derives a monotonic numeric code from a semantic version for skip/notification tracking. */
    public static long versionToCode(String version) {
        String norm = normalizeVersionTag(version);
        if (norm.isEmpty()) return 0L;
        String[] parts = norm.split("\\.");
        long major = parts.length > 0 ? parseLeadingInt(parts[0]) : 0;
        long minor = parts.length > 1 ? parseLeadingInt(parts[1]) : 0;
        long patch = parts.length > 2 ? parseLeadingInt(parts[2]) : 0;
        return major * 10000L + minor * 100L + patch;
    }

    private static int parseLeadingInt(String part) {
        if (part == null || part.isEmpty()) return 0;
        int i = 0;
        while (i < part.length() && Character.isDigit(part.charAt(i))) i++;
        if (i == 0) return 0;
        try {
            return Integer.parseInt(part.substring(0, i));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /** Returns the edition-specific static manifest asset URL on GitHub Releases CDN. */
    public static String getStaticManifestUrl(boolean isLite) {
        return isLite ? STATIC_MANIFEST_LITE_URL : STATIC_MANIFEST_FULL_URL;
    }

    /** Validates that a GitHub release asset download URL points strictly to GitHub HTTPS hosts. */
    public static boolean isAllowedDownloadUrl(String url) {
        if (url == null) return false;
        String u = url.trim();
        return u.startsWith("https://github.com/")
                || u.startsWith("https://objects.githubusercontent.com/")
                || u.startsWith("https://release-assets.githubusercontent.com/")
                || u.startsWith("https://github-releases.githubusercontent.com/");
    }

    /** Validates that a release manifest URL (or redirect hop) points strictly to GitHub HTTPS hosts. */
    public static boolean isAllowedManifestUrl(String url) {
        if (url == null) return false;
        String u = url.trim();
        return isAllowedDownloadUrl(u) || u.startsWith("https://api.github.com/");
    }

    /** Parses a lightweight static release manifest (update-lite.json / update-full.json) into an UpdateInfo record. */
    public static UpdateInfo parseStaticManifest(JSONObject json, String currentVersionName, long currentVersionCode) {
        if (json == null) return null;
        String tagName = json.optString("tag_name", "").trim();
        String verRaw = json.optString("version", "").trim();
        if (tagName.isEmpty() && !verRaw.isEmpty()) {
            tagName = verRaw.startsWith("v") || verRaw.startsWith("V") ? verRaw : "v" + verRaw;
        }
        String shortVer = normalizeVersionTag(!verRaw.isEmpty() ? verRaw : tagName);
        if (shortVer.isEmpty()) return null;

        String apkUrl = json.optString("apk_url", "").trim();
        if (!isAllowedDownloadUrl(apkUrl)) return null;

        long apkSize = json.optLong("apk_size", 0L);
        String rawSha = json.optString("sha256", "").trim().toLowerCase(Locale.US);
        String sha256 = (rawSha.length() == 64 && rawSha.matches("[0-9a-f]{64}")) ? rawSha : "";

        String publishedAt = json.optString("published_at", "").trim();
        if (publishedAt.length() >= 10) {
            publishedAt = publishedAt.substring(0, 10);
        }
        String body = json.optString("changelog", "").trim();

        UpdateInfo info = new UpdateInfo();
        info.currentVersionCode = currentVersionCode;
        info.currentVersionName = currentVersionName != null ? currentVersionName : "";
        info.remoteVersionCode = Math.max(1L, versionToCode(shortVer));
        info.remoteVersionName = !tagName.isEmpty() ? tagName : ("v" + shortVer);
        info.shortVersion = shortVer;
        info.apkUrl = apkUrl;
        info.apkSizeBytes = Math.max(0L, apkSize);
        info.sha256 = sha256;
        info.releasedAt = publishedAt;
        info.changelog = body;
        info.updateAvailable = compareVersions(shortVer, normalizeVersionTag(currentVersionName)) > 0;
        return info;
    }

    /** Parses a GitHub Releases /releases/latest JSON object into an UpdateInfo record. */
    public static UpdateInfo parseGitHubRelease(JSONObject json, String currentVersionName, long currentVersionCode, boolean isLite) {
        if (json == null) return null;
        String tagName = json.optString("tag_name", "").trim();
        String shortVer = normalizeVersionTag(tagName);
        if (shortVer.isEmpty()) return null;

        JSONArray assets = json.optJSONArray("assets");
        JSONObject chosen = selectApkAsset(assets, isLite);
        if (chosen == null) return null;

        String apkUrl = chosen.optString("browser_download_url", "").trim();
        if (!isAllowedDownloadUrl(apkUrl)) return null;

        long apkSize = chosen.optLong("size", 0L);
        String digest = chosen.optString("digest", "").trim().toLowerCase(Locale.US);
        String sha256 = "";
        if (digest.startsWith("sha256:") && digest.length() == 7 + 64) {
            sha256 = digest.substring(7);
        } else if (digest.length() == 64 && digest.matches("[0-9a-f]{64}")) {
            sha256 = digest;
        }

        String publishedAt = json.optString("published_at", "").trim();
        if (publishedAt.length() >= 10) {
            publishedAt = publishedAt.substring(0, 10);
        }
        String body = json.optString("body", "").trim();

        UpdateInfo info = new UpdateInfo();
        info.currentVersionCode = currentVersionCode;
        info.currentVersionName = currentVersionName != null ? currentVersionName : "";
        info.remoteVersionCode = Math.max(1L, versionToCode(shortVer));
        info.remoteVersionName = tagName;
        info.shortVersion = shortVer;
        info.apkUrl = apkUrl;
        info.apkSizeBytes = apkSize;
        info.sha256 = sha256;
        info.releasedAt = publishedAt;
        info.changelog = body;
        info.updateAvailable = compareVersions(shortVer, normalizeVersionTag(currentVersionName)) > 0;
        return info;
    }

    private static JSONObject selectApkAsset(JSONArray assets, boolean isLite) {
        if (assets == null || assets.length() == 0) return null;
        JSONObject bestMatch = null;
        JSONObject fallbackRelease = null;
        JSONObject fallbackAny = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) continue;
            String name = asset.optString("name", "").trim().toLowerCase(Locale.US);
            String url = asset.optString("browser_download_url", "").trim();
            if (!name.endsWith(".apk") || !isAllowedDownloadUrl(url)) continue;

            if (fallbackAny == null) fallbackAny = asset;
            boolean assetIsDebug = name.contains("debug");
            boolean assetIsLite = name.contains("lite");
            if (!assetIsDebug) {
                if (fallbackRelease == null) fallbackRelease = asset;
                if (assetIsLite == isLite) {
                    bestMatch = asset;
                    break;
                }
            }
        }
        if (bestMatch != null) return bestMatch;
        if (fallbackRelease != null) return fallbackRelease;
        return fallbackAny;
    }

    public static boolean isAutoCheckEnabled(Context context) {
        if (BuildFlavor.IS_FDROID) return false;
        try {
            return UpdateConsent.allowed(context) && context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(PREF_AUTO_CHECK, true);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void setAutoCheckEnabled(Context context, boolean enabled) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_AUTO_CHECK, enabled)
                    .apply();
            if (enabled) UpdateNotificationHelper.schedulePeriodicAlarm(context);
            else UpdateNotificationHelper.cancelScheduledChecks(context);
        } catch (Throwable ignored) {
        }
    }

    /** Clears cached OTA check timestamp after APK upgrade so the fresh build syncs immediately. */
    public static void onPackageReplaced(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_CHECK_TS, 0L)
                    .putLong(KEY_SKIPPED_POPUP_CODE, 0L)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static void setSkippedVersionCode(Context context, long versionCode) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_SKIPPED_POPUP_CODE, versionCode)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean isVersionSkipped(Context context, long versionCode) {
        if (context == null || versionCode <= 0L) return false;
        try {
            long skipped = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(KEY_SKIPPED_POPUP_CODE, 0L);
            return skipped == versionCode;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isBackgroundCheckDue(Context context) {
        if (!isAutoCheckEnabled(context)) return false;
        try {
            SharedPreferences sp = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            if (!sp.getBoolean(PREF_AUTO_CHECK, true)) {
                return false;
            }
            long lastTs = sp.getLong(KEY_LAST_CHECK_TS, 0L);
            return (System.currentTimeMillis() - lastTs) >= AUTO_CHECK_INTERVAL_MS;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static long getCurrentVersionCode(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return pi.getLongVersionCode();
            }
            return pi.versionCode;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    public static String getCurrentVersionName(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0.0";
        } catch (Throwable ignored) {
            return "1.0.0";
        }
    }

    public static String getShortCurrentVersion(Context context) {
        return normalizeVersionTag(getCurrentVersionName(context));
    }

    public static UpdateInfo getCachedUpdate(Context context) {
        if (!UpdateConsent.allowed(context)) return null;
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        long remoteCode = sp.getLong(KEY_CACHED_CODE, 0L);
        String shortVer = sp.getString(KEY_CACHED_SHORT, "");
        String apkUrl = sp.getString(KEY_CACHED_URL, "");
        String sha256 = sp.getString(KEY_CACHED_SHA256, "");
        if (remoteCode <= 0L || TextUtils.isEmpty(shortVer) || !isAllowedDownloadUrl(apkUrl)) {
            return null;
        }
        String currShort = getShortCurrentVersion(context);
        UpdateInfo info = new UpdateInfo();
        info.currentVersionCode = getCurrentVersionCode(context);
        info.currentVersionName = getCurrentVersionName(context);
        info.remoteVersionCode = remoteCode;
        info.remoteVersionName = sp.getString(KEY_CACHED_NAME, "");
        info.shortVersion = shortVer;
        info.apkUrl = apkUrl;
        info.apkSizeBytes = sp.getLong(KEY_CACHED_SIZE, 0L);
        info.sha256 = sha256;
        info.releasedAt = sp.getString(KEY_CACHED_DATE, "");
        info.changelog = sp.getString(KEY_CACHED_NOTES, "");
        info.updateAvailable = compareVersions(shortVer, currShort) > 0;
        return info;
    }

    public static void checkForUpdates(final Context context, final boolean forceManual, final CheckCallback callback) {
        checkForUpdates(context, forceManual, forceManual ? "man" : "bg", callback);
    }

    public static void checkForUpdates(final Context context, final boolean forceManual,
                                       final String checkSource, final CheckCallback callback) {
        if (BuildFlavor.IS_FDROID) {
            postCheck(callback, false, null, "Updates are managed by F-Droid.");
            return;
        }
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                if (!UpdateConsent.permits(appCtx, forceManual)) {
                    postCheck(callback, false, null, null);
                    return;
                }
                if (!isRepoConfigured()) {
                    postCheck(callback, false, null, "Update repository is not configured yet.");
                    return;
                }
                SharedPreferences sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                if (!forceManual) {
                    long lastTs = sp.getLong(KEY_LAST_CHECK_TS, 0L);
                    long now = System.currentTimeMillis();
                    long minInterval = "ui".equals(checkSource) ? UI_CHECK_INTERVAL_MS : AUTO_CHECK_INTERVAL_MS;
                    if (now - lastTs < minInterval) {
                        UpdateInfo cached = getCachedUpdate(appCtx);
                        if (cached != null) {
                            if (cached.updateAvailable) {
                                UpdateNotificationHelper.showUpdateNotification(appCtx, cached, false);
                            }
                            postCheck(callback, true, cached, null);
                            return;
                        }
                    }
                }

                try {
                    String curVerName = getCurrentVersionName(appCtx);
                    long curVerCode = getCurrentVersionCode(appCtx);

                    // 1. Primary: lightweight static GitHub Releases CDN manifest (no 60 req/hr API rate limit)
                    ManifestFetch primary = fetchManifestJson(
                            appCtx, getStaticManifestUrl(BuildFlavor.IS_LITE), forceManual, false);
                    if (primary.cancelled) {
                        postCheck(callback, false, null, null);
                        return;
                    }
                    UpdateInfo info = null;
                    if (primary.httpCode == 200 && primary.body != null) {
                        try {
                            info = parseStaticManifest(new JSONObject(primary.body), curVerName, curVerCode);
                        } catch (Throwable ignored) {
                            info = null;
                        }
                    }

                    // 2. Fallback: GitHub Releases API (keeps compatibility if static manifest is absent)
                    if (info == null) {
                        ManifestFetch fallback = fetchManifestJson(appCtx, MANIFEST_URL, forceManual, true);
                        if (fallback.cancelled) {
                            postCheck(callback, false, null, null);
                            return;
                        }
                        if (fallback.error != null) {
                            postCheck(callback, false, null,
                                    formatNetworkError(appCtx, fallback.error, "Failed to check for updates"));
                            return;
                        }
                        if (fallback.httpCode == 404) {
                            postCheck(callback, false, null, "No GitHub releases published yet.");
                            return;
                        }
                        if (fallback.httpCode != 200 || fallback.body == null) {
                            postCheck(callback, false, null, "Update check failed · HTTP " + fallback.httpCode);
                            return;
                        }
                        info = parseGitHubRelease(
                                new JSONObject(fallback.body),
                                curVerName,
                                curVerCode,
                                BuildFlavor.IS_LITE
                        );
                        if (info == null) {
                            postCheck(callback, false, null, "No valid APK asset found in the latest GitHub release.");
                            return;
                        }
                    }

                    if (!UpdateConsent.permits(appCtx, forceManual)) {
                        postCheck(callback, false, null, null);
                        return;
                    }
                    sp.edit()
                            .putLong(KEY_LAST_CHECK_TS, System.currentTimeMillis())
                            .putLong(KEY_CACHED_CODE, info.remoteVersionCode)
                            .putString(KEY_CACHED_NAME, info.remoteVersionName)
                            .putString(KEY_CACHED_SHORT, info.shortVersion)
                            .putString(KEY_CACHED_URL, info.apkUrl)
                            .putLong(KEY_CACHED_SIZE, info.apkSizeBytes)
                            .putString(KEY_CACHED_SHA256, info.sha256)
                            .putString(KEY_CACHED_DATE, info.releasedAt)
                            .putString(KEY_CACHED_NOTES, info.changelog)
                            .apply();

                    if (info.updateAvailable) {
                        UpdateNotificationHelper.showUpdateNotification(appCtx, info, false);
                    } else {
                        UpdateNotificationHelper.cancelUpdateNotification(appCtx);
                    }

                    postCheck(callback, true, info, null);
                } catch (Throwable t) {
                    postCheck(callback, false, null, formatNetworkError(appCtx, t, "Failed to check for updates"));
                }
            }
        });
    }

    private static final class ManifestFetch {
        int httpCode = -1;
        String body;
        boolean cancelled;
        Throwable error;
    }

    private static ManifestFetch fetchManifestJson(Context appCtx, String startUrl, boolean forceManual, boolean isGitHubApi) {
        ManifestFetch result = new ManifestFetch();
        HttpURLConnection conn = null;
        try {
            String currentUrl = startUrl;
            for (int redirects = 0; redirects < 6; redirects++) {
                if (!isAllowedManifestUrl(currentUrl)) {
                    result.httpCode = 403;
                    return result;
                }
                if (conn != null) {
                    UpdateConsent.end(conn);
                    conn.disconnect();
                    conn = null;
                }
                URL url = new URL(currentUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setUseCaches(false);
                conn.setRequestProperty("Cache-Control", "no-cache, no-store");
                conn.setRequestProperty("User-Agent", UPDATE_USER_AGENT);
                if (isGitHubApi && currentUrl.startsWith("https://api.github.com/")) {
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
                } else {
                    conn.setRequestProperty("Accept", "application/json");
                }

                if (!UpdateConsent.begin(appCtx, conn, forceManual)) {
                    result.cancelled = true;
                    return result;
                }
                int code = conn.getResponseCode();
                result.httpCode = code;
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (TextUtils.isEmpty(loc)) break;
                    currentUrl = new URL(url, loc).toString();
                    continue;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        char[] buf = new char[4096];
                        int n;
                        while ((n = r.read(buf)) != -1) {
                            if (!UpdateConsent.current(conn)) {
                                result.cancelled = true;
                                return result;
                            }
                            sb.append(buf, 0, n);
                            if (sb.length() > MAX_MANIFEST_CHARS) {
                                result.httpCode = 413;
                                return result;
                            }
                        }
                    }
                    if (!UpdateConsent.current(conn)) {
                        result.cancelled = true;
                        return result;
                    }
                    result.body = sb.toString();
                }
                return result;
            }
        } catch (Throwable t) {
            if (conn != null && !UpdateConsent.current(conn)) {
                result.cancelled = true;
            } else {
                result.error = t;
            }
        } finally {
            if (conn != null) {
                UpdateConsent.end(conn);
                conn.disconnect();
            }
        }
        return result;
    }

    public static void downloadAndVerifyApk(final Context context, final UpdateInfo info, final DownloadCallback callback) {
        if (BuildFlavor.IS_FDROID) {
            postDownloadComplete(callback, false, "Updates are managed by F-Droid.");
            return;
        }
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                if (!UpdateConsent.allowed(appCtx)) {
                    postDownloadComplete(callback, false, "Online updates are turned off.");
                    return;
                }
                if (info == null || TextUtils.isEmpty(info.apkUrl) || !isAllowedDownloadUrl(info.apkUrl)) {
                    postDownloadComplete(callback, false, "Invalid release download URL.");
                    return;
                }

                File finalFile = UpdateFileProvider.getUpdateFile(appCtx);
                File tmpFile = new File(finalFile.getParentFile(), "update.apk.tmp");
                HttpURLConnection conn = null;

                try {
                    if (tmpFile.exists()) {
                        tmpFile.delete();
                    }

                    postDownloadProgress(callback, 0, 0L, info.apkSizeBytes, "Preparing download…");
                    String currentUrl = info.apkUrl;
                    int code = -1;
                    for (int redirects = 0; redirects < 6; redirects++) {
                        if (!isAllowedDownloadUrl(currentUrl)) {
                            postDownloadComplete(callback, false, "Blocked redirect to untrusted host.");
                            return;
                        }
                        if (conn != null) {
                            UpdateConsent.end(conn);
                            conn.disconnect();
                        }
                        URL url = new URL(currentUrl);
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setInstanceFollowRedirects(false);
                        conn.setRequestMethod("GET");
                        conn.setConnectTimeout(10000);
                        conn.setReadTimeout(20000);
                        conn.setUseCaches(false);
                        conn.setRequestProperty("User-Agent", UPDATE_USER_AGENT);

                        if (!UpdateConsent.begin(appCtx, conn, true)) {
                            postDownloadComplete(callback, false, "Online updates are turned off.");
                            return;
                        }
                        code = conn.getResponseCode();
                        if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                            String loc = conn.getHeaderField("Location");
                            if (TextUtils.isEmpty(loc)) break;
                            currentUrl = new URL(url, loc).toString();
                            continue;
                        }
                        break;
                    }

                    if (code != 200) {
                        postDownloadComplete(callback, false, "Failed to download APK (HTTP " + code + ")");
                        return;
                    }

                    long total = conn.getContentLengthLong();
                    if (total <= 0L) {
                        total = info.apkSizeBytes;
                    }

                    MessageDigest sha = MessageDigest.getInstance("SHA-256");
                    byte[] buf = new byte[16384];
                    long downloaded = 0L;
                    int lastPercent = -1;
                    byte[] header = new byte[4];
                    int headerLen = 0;

                    try (InputStream is = conn.getInputStream();
                         FileOutputStream fos = new FileOutputStream(tmpFile)) {
                        int read;
                        while ((read = is.read(buf)) != -1) {
                            if (!UpdateConsent.current(conn)) throw new java.io.InterruptedIOException();
                            if (headerLen < 4) {
                                int copy = Math.min(4 - headerLen, read);
                                System.arraycopy(buf, 0, header, headerLen, copy);
                                headerLen += copy;
                            }
                            fos.write(buf, 0, read);
                            sha.update(buf, 0, read);
                            downloaded += read;
                            int pct = (total > 0L) ? (int) Math.min(100L, (downloaded * 100L) / total) : 0;
                            if (pct != lastPercent) {
                                lastPercent = pct;
                                String status = String.format(
                                        Locale.US,
                                        "Downloading: %d%% (%d / %d KB)",
                                        pct,
                                        downloaded / 1024L,
                                        Math.max(1L, total / 1024L)
                                );
                                postDownloadProgress(callback, pct, downloaded, total, status);
                            }
                        }
                        fos.flush();
                    }

                    if (headerLen < 4 || header[0] != 'P' || header[1] != 'K' || header[2] != 3 || header[3] != 4) {
                        tmpFile.delete();
                        postDownloadComplete(callback, false, "Downloaded file is not a valid APK archive.");
                        return;
                    }

                    if (!TextUtils.isEmpty(info.sha256) && info.sha256.length() == 64) {
                        postDownloadProgress(callback, 100, downloaded, total, "Verifying SHA-256 checksum…");
                        String actualSha = bytesToHex(sha.digest());
                        if (!info.sha256.equalsIgnoreCase(actualSha)) {
                            tmpFile.delete();
                            postDownloadComplete(callback, false, "SHA-256 verification failed — the file may be corrupted.");
                            return;
                        }
                    }

                    if (!UpdateConsent.current(conn)) throw new java.io.InterruptedIOException();
                    if (finalFile.exists()) {
                        finalFile.delete();
                    }
                    if (!tmpFile.renameTo(finalFile)) {
                        tmpFile.delete();
                        postDownloadComplete(callback, false, "Could not save update file to cache.");
                        return;
                    }

                    postDownloadComplete(callback, true, null);
                } catch (Throwable t) {
                    if (tmpFile.exists()) {
                        tmpFile.delete();
                    }
                    postDownloadComplete(callback, false, formatNetworkError(appCtx, t, "Download failed"));
                } finally {
                    if (conn != null) {
                        UpdateConsent.end(conn);
                        conn.disconnect();
                    }
                }
            }
        });
    }

    public static String formatNetworkError(Context context, Throwable t, String prefix) {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null && cm.getActiveNetwork() == null) {
                return "No internet connection (check Wi-Fi or mobile data).";
            }
        } catch (Throwable ignored) {
        }
        boolean dnsOrConnectError = (t instanceof java.net.UnknownHostException)
                || (t instanceof java.net.SocketTimeoutException)
                || (t instanceof java.net.ConnectException)
                || (t != null && t.getCause() instanceof java.net.UnknownHostException);
        if (dnsOrConnectError && context != null) {
            try {
                String mode = Settings.Global.getString(context.getContentResolver(), "private_dns_mode");
                String host = Settings.Global.getString(context.getContentResolver(), "private_dns_specifier");
                if ("hostname".equalsIgnoreCase(mode) && host != null && !host.trim().isEmpty()) {
                    return prefix + ": Private DNS (" + host.trim()
                            + ") did not respond. Switch or disable Private DNS and retry.";
                }
            } catch (Throwable ignored) {
            }
        }
        if (t instanceof java.net.SocketTimeoutException) return prefix + ". Request timed out.";
        if (t instanceof javax.net.ssl.SSLException) return prefix + ". Secure connection error.";
        if (dnsOrConnectError) return prefix + ". Check your internet connection.";
        return prefix + ". Please try again later.";
    }

    public static boolean canInstallPackages(Context context) {
        try {
            return context.getPackageManager().canRequestPackageInstalls();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static void openUnknownSourcesSettings(Activity activity) {
        try {
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName())));
        } catch (RuntimeException ignored) {
            try { activity.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS)); }
            catch (RuntimeException unavailable) { /* OEM does not expose a settings panel. */ }
        }
    }

    public static boolean launchPackageInstaller(Activity activity) {
        if (!UpdateConsent.allowed(activity)) return false;
        File apk = UpdateFileProvider.getUpdateFile(activity);
        if (!apk.exists() || apk.length() <= 0L) {
            return false;
        }
        try {
            Uri uri = UpdateFileProvider.getUpdateUri();
            Intent intent = new Intent(activity, ApkInstallActivity.class);
            intent.setDataAndType(uri, ApkInstallActivity.APK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static void postCheck(final CheckCallback cb, final boolean ok, final UpdateInfo info, final String err) {
        if (cb == null) return;
        mainHandler().post(new Runnable() {
            @Override
            public void run() {
                cb.onResult(ok, info, err);
            }
        });
    }

    private static void postDownloadProgress(final DownloadCallback cb, final int pct, final long dl,
                                             final long total, final String text) {
        if (cb == null) return;
        mainHandler().post(new Runnable() {
            @Override
            public void run() {
                cb.onProgress(pct, dl, total, text);
            }
        });
    }

    private static void postDownloadComplete(final DownloadCallback cb, final boolean ok, final String err) {
        if (cb == null) return;
        mainHandler().post(new Runnable() {
            @Override
            public void run() {
                cb.onComplete(ok, err);
            }
        });
    }
}
