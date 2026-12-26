package dev.reroute.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import dev.reroute.app.drivers.OemDriverRegistry;
import dev.reroute.app.drivers.profile.EffectiveDriverConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Privacy-safe Diagnostics Diagnostics Report generator & JSON profile backup/restore helper.
 */
public final class SettingsBackupHelper {

    private static final String PREFS_CHARGE = "gemini_charge_monitor_prefs";

    private SettingsBackupHelper() {
    }

    public static String buildDiagnosticsReport(Context context) {
        StringBuilder sb = new StringBuilder();
        String ver = AppUpdateManager.getCurrentVersionName(context);
        long code = AppUpdateManager.getCurrentVersionCode(context);
        OriginOsTweaksEngine.HardwareSnapshot hw = OriginOsTweaksEngine.readHardwareSnapshot(context);

        GestureSetupCheck.State access = GestureSetupCheck.read(context);
        boolean a11y = access.ready();
        boolean writeSecure = context.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
        boolean writeSys = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context);
        ShizukuHelper.State shizuku = ShizukuHelper.getState(context);
        boolean master = GeminiPowerService.isMasterEnabled(context);

        OemDriverRegistry.ResolutionResult drvRes = OemDriverRegistry.ensureInitialized(context);
        EffectiveDriverConfig profCfg = OemDriverRegistry.getActiveConfig(context);

        sb.append("=== Reroute · Diagnostics ===\n");
        sb.append("APK version: ").append(ver).append(" (code=").append(code).append(")\n");
        sb.append("ActiveDriver: ").append(drvRes.driver.getClass().getSimpleName())
                .append(" (").append(drvRes.driver.getCompactDriverBadge(drvRes.fingerprint))
                .append(", id=").append(drvRes.driver.getDriverId())
                .append(", match=").append(drvRes.matchReason).append(")\n");
        sb.append("ProfileVersion: v").append(profCfg.profileVersion)
                .append(" (").append(profCfg.source).append(")\n");
        sb.append("AppliedOverrides: ").append(profCfg.formatOverridesSummary()).append("\n");
        sb.append("Shell / Model: ").append(RomProfile.getOsShortLabel(context)).append(" · ")
                .append(RomProfile.getAnalyticsDeviceModel()).append(" · SoC: ").append(hw.socName).append("\n");
        sb.append("Firmware: ").append(hw.osDisplayId).append(" (Android ").append(Build.VERSION.RELEASE)
                .append(" / API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Screen / RAM: ").append(hw.refreshRateHz).append(" Hz · ").append(hw.densityDpi)
                .append(" dpi · ").append(String.format(Locale.US, "%.1f/%.1f GB", hw.ramFreeGb, hw.ramTotalGb)).append("\n");
        sb.append("Master Switch: ").append(master ? "ON" : "PAUSED").append("\n");
        GeminiPowerService probe = GeminiPowerService.instance;
        sb.append("Accessibility: ").append(!access.readable ? "UNKNOWN" : a11y ? "ACTIVE"
                : access.listed ? "DISCONNECTED" : "OFF")
                .append(" (listed=").append(access.listed).append(", bound=").append(access.bound)
                .append(", global=").append(access.global).append(", check=")
                .append(GestureSetupCheck.result(access)).append(", windowProbe=")
                .append(probe == null ? "unavailable" : probe.windowProbe()).append(")\n");
        sb.append("Anti-sleep: DozeExempt=").append(RomProfile.isIgnoringBatteryOptimizations(context) ? "YES" : "NO").append("\n");
        sb.append("WRITE_SECURE_SETTINGS: ").append(writeSecure ? "GRANTED" : "DENIED")
                .append(" · WRITE_SETTINGS: ").append(writeSys ? "YES" : "NO").append("\n");
        sb.append("Shizuku: ").append(shizuku.name()).append("\n");
        sb.append("Private DNS: ").append(OriginOsTweaksEngine.getCurrentPrivateDnsLabel(context)).append("\n");
        sb.append("Triggers: ")
                .append("PowerWallet=").append(GeminiPowerService.isPrefEnabled(context, GeminiPowerService.PREF_WALLET_CTS, true))
                .append(" (speed=").append(GeminiPowerService.getWalletSpeedLabel(
                        GeminiPowerService.getPrefInt(context, GeminiPowerService.PREF_WALLET_CTS_SPEED, GeminiPowerService.WALLET_SPEED_RELIABLE)))
                .append("), VTouch=").append(GeminiPowerService.isPrefEnabled(context, GeminiPowerService.PREF_VTOUCH_CTS, true))
                .append(", BackTap=").append(GeminiPowerService.isPrefEnabled(context, GeminiPowerService.PREF_BACK_TAP_CTS, false))
                .append(", BottomPill=").append(GeminiPowerService.isPrefEnabled(context, GeminiPowerService.PREF_BOTTOM_PILL_CTS, false))
                .append(", AutoTTS=").append(GeminiPowerService.isPrefEnabled(context, GeminiPowerService.PREF_AUTO_TTS, true))
                .append("\n");
        AssistantTiming timing = AssistantTiming.read(context, profCfg);
        sb.append("Hook (ms): ").append(timing.diagnostic()).append("\n");
        AssistantTiming.Sample sample = AssistantTiming.latest(profCfg.driverId);
        if (sample != null) {
            sb.append("Last gesture: ").append(sample.voice ? "Hi Jovi" : "power")
                    .append(sample.locked ? " locked" : " unlocked")
                    .append(", target=").append(sample.requested).append(", actual=").append(sample.elapsed()).append(" ms\n");
        }
        sb.append("Gemini 0.5s diagnostics: ").append(GeminiPowerService.getLastAssistantDiagnosticSummary()).append("\n");
        sb.append(ServiceGuard.voiceSummary()).append("\n");
        int hold = GeminiPowerService.getPrefInt(context, GeminiPowerService.PREF_POWER_HOLD_ACTION,
                GeminiPowerService.ACTION_GEMINI);
        boolean panel = hold == GeminiPowerService.ACTION_GOOGLE_PANEL
                || (hold == GeminiPowerService.ACTION_GEMINI_MIC && PowerAppPicker.panelTarget(context) != null);
        sb.append("Power-hold action: ").append(panel ? "System Google panel"
                : hold == GeminiPowerService.ACTION_GEMINI_MIC ? "Microphone in chat"
                : GeminiPowerService.getTriggerActionLabel(hold))
                .append(", GoogleSelected=").append(GoogleAssistPanel.selected(context)).append("\n");
        GeminiPowerService current = GeminiPowerService.instance;
        if (current != null && current.lastHoldWasGemini()) {
            sb.append("Last VoiceInteraction request: ").append(TriggerActivity.getLastLaunchState())
                    .append(" (vis=").append(VoiceAssistInvoker.getLastError()).append(")\n");
        }
        sb.append("Power button (OS): ").append(readPowerButtonSettingsSummary(context)).append("\n");
        if (RomProfile.isOriginOs(context)) {
            sb.append("Hold auto-restore: ").append(RestoreScope.vivoAuto(context)).append("\n");
            sb.append("Loop Home screens: ").append(current == null ? "no_service" : current.homeLoopSummary()).append("\n");
        }
        sb.append("CTS diagnostics: ").append(GeminiPowerService.getLastCtsDiagnosticSummary()).append("\n");
        sb.append("BottomPill: state=").append(GeminiPowerService.getBottomPillDiagnosticState())
                .append(" (").append(GeminiPowerService.getBottomPillMetaSummary(context)).append(")\n");
        sb.append("CrashLog: ").append(LocalCrashLog.getLastCrashSummaryForReport(context)).append("\n");
        sb.append("AI exclusions: ").append(GeminiPowerService.getExcludedPackages(context).size()).append(" packages\n");
        sb.append("Triggers: session=").append(GeminiPowerService.getTriggerCount())
                .append(", today=").append(LocalUsagePrefs.getTodayTriggers(context))
                .append(", total=").append(LocalUsagePrefs.getLifetimeTriggers(context)).append("\n");
        sb.append("Privacy: offline-first, zero telemetry.\n");
        return sb.toString();
    }

    private static String readPowerButtonSettingsSummary(Context context) {
        return OemDriverRegistry.getActiveDriver(context).readPowerButtonSettingsSummary(context);
    }

    public static boolean copyToClipboard(Context context, String label, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return false;
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String readFromClipboard(Context context) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return "";
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                return clip.getItemAt(0).getText().toString().trim();
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static String exportProfileJson(Context context) throws Exception {
        JSONObject root = new JSONObject();
        root.put("schema", "reroute_profile_v1");
        root.put("appVersion", AppUpdateManager.getShortCurrentVersion(context));
        root.put("exportedAt", System.currentTimeMillis());

        SharedPreferences trigSp = GeminiPowerService.getPrefs(context);
        JSONObject trigJson = serializePrefs(trigSp);
        root.put("triggerPrefs", trigJson);

        SharedPreferences chargeSp = context.getSharedPreferences(PREFS_CHARGE, Context.MODE_PRIVATE);
        root.put("chargePrefs", serializePrefs(chargeSp));

        root.put("dnsPreset", OriginOsTweaksEngine.getCurrentPrivateDnsPreset(context));
        root.put("dnsCustomHost", OriginOsTweaksEngine.getCustomPrivateDnsHost(context));
        return root.toString(2);
    }

    public static String importProfileJson(Context context, String rawJson) throws Exception {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty profile JSON");
        }
        JSONObject root = new JSONObject(rawJson.trim());
        String schema = root.optString("schema", "");
        if (!"reroute_profile_v1".equals(schema)) {
            throw new IllegalArgumentException("Unsupported profile format");
        }

        int restoredKeys = 0;
        JSONObject trigObj = root.optJSONObject("triggerPrefs");
        if (trigObj != null) {
            restoredKeys += deserializePrefs(GeminiPowerService.getPrefs(context), trigObj);
            // Reset cached excluded packages set if present
            if (trigObj.has(GeminiPowerService.PREF_EXCLUDED_PACKAGES)) {
                JSONArray arr = trigObj.optJSONArray(GeminiPowerService.PREF_EXCLUDED_PACKAGES);
                if (arr != null) {
                    Set<String> pkgs = new HashSet<String>();
                    for (int i = 0; i < arr.length(); i++) {
                        String p = arr.optString(i, "").trim();
                        if (!p.isEmpty()) pkgs.add(p);
                    }
                    GeminiPowerService.setExcludedPackages(context, pkgs);
                }
            }
            if (trigObj.has(GeminiPowerService.PREF_BOTTOM_PILL_EXCLUDED_PACKAGES)) {
                JSONArray arr = trigObj.optJSONArray(GeminiPowerService.PREF_BOTTOM_PILL_EXCLUDED_PACKAGES);
                if (arr != null) {
                    Set<String> pkgs = new HashSet<String>();
                    for (int i = 0; i < arr.length(); i++) {
                        String p = arr.optString(i, "").trim();
                        if (!p.isEmpty()) pkgs.add(p);
                    }
                    GeminiPowerService.setBottomPillExcludedPackages(context, pkgs);
                }
            }
        }

        JSONObject chargeObj = root.optJSONObject("chargePrefs");
        if (chargeObj != null) {
            restoredKeys += deserializePrefs(context.getSharedPreferences(PREFS_CHARGE, Context.MODE_PRIVATE), chargeObj);
        }

        String customHost = root.optString("dnsCustomHost", "").trim();
        int dnsPreset = root.optInt("dnsPreset", OriginOsTweaksEngine.DNS_AUTO);
        if (!customHost.isEmpty() && (dnsPreset == OriginOsTweaksEngine.DNS_CUSTOM || dnsPreset > OriginOsTweaksEngine.DNS_ADGUARD)) {
            OriginOsTweaksEngine.applyCustomPrivateDns(context, customHost);
        } else if (dnsPreset >= OriginOsTweaksEngine.DNS_AUTO && dnsPreset <= OriginOsTweaksEngine.DNS_ADGUARD) {
            OriginOsTweaksEngine.applyPrivateDnsPreset(context, dnsPreset);
        }

        GeminiPowerService.reloadTriggerConfigs();
        return "Parameters restored: " + restoredKeys;
    }

    @SuppressWarnings("unchecked")
    private static JSONObject serializePrefs(SharedPreferences sp) throws Exception {
        JSONObject obj = new JSONObject();
        Map<String, ?> all = sp.getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof String) {
                obj.put(k, v);
            } else if (v instanceof Float) {
                obj.put(k, ((Float) v).doubleValue());
            } else if (v instanceof Set<?>) {
                JSONArray arr = new JSONArray();
                for (Object item : (Set<?>) v) {
                    if (item != null) arr.put(item.toString());
                }
                obj.put(k, arr);
            }
        }
        return obj;
    }

    private static int deserializePrefs(SharedPreferences sp, JSONObject obj) throws Exception {
        Map<String, ?> existing = sp.getAll();
        SharedPreferences.Editor ed = sp.edit();
        int count = 0;
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = obj.get(k);
            Object prev = existing != null ? existing.get(k) : null;
            boolean expectFloat = (prev instanceof Float)
                    || "cal_power_mult".equals(k)
                    || "cal_current_div".equals(k);
            boolean expectLong = (prev instanceof Long)
                    || k.endsWith("_ts")
                    || k.endsWith("_time");

            if (v instanceof Boolean) {
                ed.putBoolean(k, (Boolean) v);
                count++;
            } else if (v instanceof Number) {
                Number num = (Number) v;
                if (expectFloat || v instanceof Double || v instanceof Float) {
                    ed.putFloat(k, num.floatValue());
                } else if (expectLong || v instanceof Long) {
                    ed.putLong(k, num.longValue());
                } else {
                    ed.putInt(k, num.intValue());
                }
                count++;
            } else if (v instanceof String) {
                ed.putString(k, (String) v);
                count++;
            } else if (v instanceof JSONArray) {
                JSONArray arr = (JSONArray) v;
                Set<String> set = new HashSet<String>();
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "").trim();
                    if (!s.isEmpty()) set.add(s);
                }
                ed.putStringSet(k, set);
                count++;
            }
        }
        ed.apply();
        return count;
    }
}
