package dev.reroute.app;

import org.json.JSONArray;
import org.json.JSONObject;

public final class AppUpdateManagerTest {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) throws Exception {
        check("1.2.3".equals(AppUpdateManager.normalizeVersionTag("v1.2.3")), "strip lowercase v");
        check("1.2.3".equals(AppUpdateManager.normalizeVersionTag("V1.2.3-beta")), "strip uppercase V and suffix");
        check("2.0.0".equals(AppUpdateManager.normalizeVersionTag(" 2.0.0 ")), "trim whitespace");
        check("".equals(AppUpdateManager.normalizeVersionTag(null)), "null safe");

        check(AppUpdateManager.compareVersions("v1.2.10", "1.2.2") > 0, "semver minor/patch numeric order");
        check(AppUpdateManager.compareVersions("v1.0.0", "1.0.0") == 0, "equal versions");
        check(AppUpdateManager.compareVersions("1.0.0", "v1.0.1") < 0, "older version");
        check(AppUpdateManager.compareVersions("2.0", "1.9.9") > 0, "major bump");

        check(AppUpdateManager.isAllowedDownloadUrl("https://github.com/owner/repo/releases/download/v1.1.0/Reroute_v1.1.0_release.apk"),
                "github.com release download allowed");
        check(AppUpdateManager.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123"),
                "objects.githubusercontent.com redirect allowed");
        check(AppUpdateManager.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/a/b.apk"),
                "release-assets.githubusercontent.com allowed");
        check(!AppUpdateManager.isAllowedDownloadUrl("http://github.com/owner/repo/releases/download/v1.1.0/a.apk"),
                "plain HTTP rejected");
        check(!AppUpdateManager.isAllowedDownloadUrl("https://evil.example/Reroute.apk"),
                "third-party host rejected");
        check(!AppUpdateManager.isAllowedDownloadUrl(null), "null URL rejected");

        String validSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        JSONObject release = new JSONObject();
        release.put("tag_name", "v1.2.0");
        release.put("published_at", "2026-12-27T10:15:00Z");
        release.put("body", "- Fixed gesture timing\n- Added icon pack");
        JSONArray assets = new JSONArray();
        assets.put(new JSONObject()
                .put("name", "Reroute_v1.2.0_debug.apk")
                .put("size", 11000000L)
                .put("browser_download_url", "https://github.com/owner/repo/releases/download/v1.2.0/Reroute_v1.2.0_debug.apk"));
        assets.put(new JSONObject()
                .put("name", "Reroute_v1.2.0_lite_release.apk")
                .put("size", 3500000L)
                .put("browser_download_url", "https://github.com/owner/repo/releases/download/v1.2.0/Reroute_v1.2.0_lite_release.apk"));
        assets.put(new JSONObject()
                .put("name", "Reroute_v1.2.0_release.apk")
                .put("size", 14000000L)
                .put("digest", "sha256:" + validSha)
                .put("browser_download_url", "https://github.com/owner/repo/releases/download/v1.2.0/Reroute_v1.2.0_release.apk"));
        release.put("assets", assets);

        AppUpdateManager.UpdateInfo full = AppUpdateManager.parseGitHubRelease(release, "1.0.0", 100L, false);
        check(full != null, "parsed full release");
        check(full.updateAvailable, "1.2.0 > 1.0.0 triggers update");
        check("1.2.0".equals(full.shortVersion), "normalized shortVersion");
        check(full.apkUrl.endsWith("Reroute_v1.2.0_release.apk"), "full build selects non-lite release APK");
        check(validSha.equals(full.sha256), "parses optional sha256 digest");
        check("2026-12-27".equals(full.releasedAt), "parses ISO date prefix");

        AppUpdateManager.UpdateInfo lite = AppUpdateManager.parseGitHubRelease(release, "1.2.0", 120L, true);
        check(lite != null, "parsed lite release");
        check(!lite.updateAvailable, "same version does not flag update");
        check(lite.apkUrl.endsWith("Reroute_v1.2.0_lite_release.apk"), "lite build selects lite APK");

        JSONObject noApk = new JSONObject();
        noApk.put("tag_name", "v1.3.0");
        noApk.put("assets", new JSONArray().put(new JSONObject()
                .put("name", "checksums.txt")
                .put("browser_download_url", "https://github.com/owner/repo/releases/download/v1.3.0/checksums.txt")));
        check(AppUpdateManager.parseGitHubRelease(noApk, "1.0.0", 100L, false) == null,
                "release without APK asset returns null");

        check(AppUpdateManager.getStaticManifestUrl(true).endsWith("/releases/latest/download/update-lite.json"),
                "lite static manifest URL");
        check(AppUpdateManager.getStaticManifestUrl(false).endsWith("/releases/latest/download/update-full.json"),
                "full static manifest URL");
        check(AppUpdateManager.isAllowedManifestUrl(AppUpdateManager.getStaticManifestUrl(true)),
                "static manifest host allowed");
        check(AppUpdateManager.isAllowedManifestUrl(AppUpdateManager.MANIFEST_URL),
                "GitHub API fallback host allowed");
        check(!AppUpdateManager.isAllowedManifestUrl("https://evil.example/update-lite.json"),
                "untrusted manifest host rejected");

        JSONObject staticManifest = new JSONObject()
                .put("schema", 1)
                .put("tag_name", "v1.0.7")
                .put("version", "1.0.7")
                .put("edition", "lite")
                .put("published_at", "2026-12-30T00:00:00Z")
                .put("apk_url", "https://github.com/lkeen553A/reroute/releases/download/v1.0.7/Reroute_Lite_v1.0.7_release.apk")
                .put("apk_size", 715000L)
                .put("sha256", validSha)
                .put("changelog", "- Lightweight daily manifest check");
        AppUpdateManager.UpdateInfo parsedStatic = AppUpdateManager.parseStaticManifest(staticManifest, "1.0.6-lite", 106L);
        check(parsedStatic != null, "parsed static manifest");
        check(parsedStatic.updateAvailable, "1.0.7 > 1.0.6-lite flags update");
        check("1.0.7".equals(parsedStatic.shortVersion), "static shortVersion");
        check(validSha.equals(parsedStatic.sha256), "static sha256 parsed");
        check("2026-12-30".equals(parsedStatic.releasedAt), "static date prefix");

        AppUpdateManager.UpdateInfo upToDate = AppUpdateManager.parseStaticManifest(staticManifest, "1.0.7-lite", 107L);
        check(upToDate != null && !upToDate.updateAvailable, "same version static manifest does not flag update");

        JSONObject badHostManifest = new JSONObject(staticManifest.toString())
                .put("apk_url", "https://evil.example/Reroute.apk");
        check(AppUpdateManager.parseStaticManifest(badHostManifest, "1.0.6", 106L) == null,
                "static manifest with non-GitHub apk_url rejected");

        System.out.println("PASS GitHub Releases OTA version normalization, static manifest, comparison, URL allowlist, and asset selection");
    }
}
