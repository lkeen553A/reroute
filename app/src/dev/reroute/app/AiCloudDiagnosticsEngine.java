package dev.reroute.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLHandshakeException;

/**
 * Neutral Network & AI Cloud Technical Diagnostics Engine.
 * Audits local device configuration (system Private DNS, proxy, network transport,
 * timezone/locale, disabled AI packages) and runs read-only DNS + TLS/HTTPS probes.
 */
public final class AiCloudDiagnosticsEngine {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static final class EndpointProbe {
        public final String label;
        public final String host;
        public boolean dnsOk;
        public String resolvedIp;
        public long dnsMs;
        public boolean tlsOk;
        public int httpCode;
        public long totalMs;
        public String errorKind; // "ok", "dns_fail", "timeout", "tls_error", "geo_block", "rate_limit", "net_error"
        public String detail;

        public EndpointProbe(String label, String host) {
            this.label = label;
            this.host = host;
        }
    }

    public static final class DiagnosticsReport {
        public String privateDnsMode;
        public String privateDnsHost;
        public String systemProxy;
        public String networkSummary;
        public String timezoneId;
        public String localeTag;
        public boolean localAppConflict;
        public String localAuditNote;
        public String dnsCheckSummary;
        public boolean dnsIssueSuspected;
        public final List<EndpointProbe> probes = new ArrayList<EndpointProbe>();
        public String verdictTitle;
        public String verdictBody;
        public int verdictTone; // 0=ok(green), 1=warn(amber), 2=error(red)
    }

    public interface Callback {
        void onProgress(String step);
        void onComplete(DiagnosticsReport report);
    }

    private AiCloudDiagnosticsEngine() {
    }

    public static void runFullDiagnostics(final Context context, final Callback cb) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                DiagnosticsReport r = new DiagnosticsReport();

                // 1. Local Configuration Audit (confirms our app does NOT break cloud services)
                postProgress(cb, "1/3 · Auditing local DNS, network, and package settings...");
                try {
                    String mode = Settings.Global.getString(appCtx.getContentResolver(), "private_dns_mode");
                    String spec = Settings.Global.getString(appCtx.getContentResolver(), "private_dns_specifier");
                    r.privateDnsMode = mode != null ? mode : "opportunistic";
                    r.privateDnsHost = (spec != null && !spec.trim().isEmpty()) ? spec.trim() : "not set";
                } catch (Throwable ignored) {
                    r.privateDnsMode = "N/A";
                    r.privateDnsHost = "N/A";
                }
                try {
                    String proxy = Settings.Global.getString(appCtx.getContentResolver(), Settings.Global.HTTP_PROXY);
                    r.systemProxy = (proxy != null && !proxy.trim().isEmpty() && !":0".equals(proxy.trim())) ? proxy.trim() : "no";
                } catch (Throwable ignored) {
                    r.systemProxy = "no";
                }
                r.networkSummary = describeActiveTransport(appCtx);
                TimeZone tz = TimeZone.getDefault();
                int offHrs = tz.getRawOffset() / 3600000;
                r.timezoneId = tz.getID() + " (UTC" + (offHrs >= 0 ? "+" : "") + offHrs + ")";
                r.localeTag = Locale.getDefault().toLanguageTag();

                // Verify none of the core Google / OEM AI packages are disabled
                List<String> disabledAi = findDisabledAiPackages(appCtx);
                if (!disabledAi.isEmpty()) {
                    r.localAppConflict = true;
                    r.localAuditNote = "Disabled system packages detected: " + android.text.TextUtils.join(", ", disabledAi);
                } else {
                    r.localAppConflict = false;
                    r.localAuditNote = "All system packages of Google / " + RomProfile.getVoiceAssistantName(appCtx)
                            + " active; proxy and certificates were not changed.";
                }

                // 2. Probe key Cloud AI & baseline connectivity endpoints
                postProgress(cb, "2/3 · Checking Google / Gemini server response (DNS + TLS + HTTP)...");
                EndpointProbe pGemini = probeHttpsEndpoint("Gemini Cloud", "gemini.google.com", "https://gemini.google.com/");
                EndpointProbe pApi = probeHttpsEndpoint("Gemini API", "generativelanguage.googleapis.com", "https://generativelanguage.googleapis.com/");
                EndpointProbe pGoogle = probeHttpsEndpoint("Google Core", "www.googleapis.com", "https://www.googleapis.com/generate_204");
                postProgress(cb, "3/3 · Checking Vivo AI cloud & baseline internet endpoint...");
                EndpointProbe pVivoAi = probeHttpsEndpoint("Vivo AI Enhance", "image-enhance.vivo.com.cn", "https://image-enhance.vivo.com.cn/");
                EndpointProbe pVivoAigc = probeHttpsEndpoint("Vivo AI Eraser", "imagic-unified-prd.vivo.com.cn", "https://imagic-unified-prd.vivo.com.cn/");
                EndpointProbe pControl = probeHttpsEndpoint("GitHub API", "api.github.com", "https://api.github.com/");

                r.probes.add(pGemini);
                r.probes.add(pApi);
                r.probes.add(pGoogle);
                if (!RomProfile.isColorOs(appCtx)) {
                    r.probes.add(pVivoAi);
                    r.probes.add(pVivoAigc);
                }
                r.probes.add(pControl);

                // System DNS resolution summary (strictly local / read-only)
                boolean sinkholed = pGemini.resolvedIp != null && (pGemini.resolvedIp.startsWith("127.")
                        || "0.0.0.0".equals(pGemini.resolvedIp)
                        || pGemini.resolvedIp.startsWith("10."));
                r.dnsIssueSuspected = (!pGemini.dnsOk) || sinkholed;
                if (!pGemini.dnsOk) {
                    r.dnsCheckSummary = "System DNS could not resolve gemini.google.com";
                } else if (sinkholed) {
                    r.dnsCheckSummary = "System DNS returned a local address (" + pGemini.resolvedIp + ")";
                } else {
                    r.dnsCheckSummary = "System DNS: " + pGemini.resolvedIp + " (" + pGemini.dnsMs + " ms)";
                }

                // 3. Build factual, neutral verdict
                buildVerdict(r, pGemini, pApi, pControl, !RomProfile.isColorOs(appCtx) ? pVivoAi : null,
                        !RomProfile.isColorOs(appCtx) ? pVivoAigc : null);
                postComplete(cb, r);
            }
        });
    }

    private static EndpointProbe probeHttpsEndpoint(String label, String host, String urlStr) {
        EndpointProbe p = new EndpointProbe(label, host);
        long tStart = SystemClock.elapsedRealtime();
        try {
            InetAddress addr = InetAddress.getByName(host);
            p.dnsMs = Math.max(1L, SystemClock.elapsedRealtime() - tStart);
            p.dnsOk = true;
            p.resolvedIp = addr.getHostAddress();
            if (p.resolvedIp != null && (p.resolvedIp.startsWith("127.") || "0.0.0.0".equals(p.resolvedIp))) {
                p.errorKind = "dns_fail";
                p.detail = "Local DNS response (" + p.resolvedIp + ")";
                p.totalMs = p.dnsMs;
                return p;
            }
        } catch (UnknownHostException uhe) {
            p.dnsOk = false;
            p.errorKind = "dns_fail";
            p.detail = "DNS not resolving";
            p.totalMs = SystemClock.elapsedRealtime() - tStart;
            return p;
        } catch (Throwable t) {
            p.dnsOk = false;
            p.errorKind = "net_error";
            p.detail = "DNS error";
            p.totalMs = SystemClock.elapsedRealtime() - tStart;
            return p;
        }

        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("HEAD");
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(3500);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)");
            int code = conn.getResponseCode();
            p.tlsOk = true;
            p.httpCode = code;
            p.totalMs = Math.max(1L, SystemClock.elapsedRealtime() - tStart);

            if (code == 403 || code == 451) {
                p.errorKind = "geo_block";
                p.detail = "HTTP " + code + " (service limit)";
            } else if (code == 429) {
                p.errorKind = "rate_limit";
                p.detail = "HTTP 429 (rate limit)";
            } else {
                p.errorKind = "ok";
                p.detail = "HTTP " + code + " · " + p.totalMs + " ms";
            }
        } catch (SocketTimeoutException ste) {
            p.tlsOk = false;
            p.errorKind = "timeout";
            p.detail = "TLS timeout (>3.5 s)";
            p.totalMs = SystemClock.elapsedRealtime() - tStart;
        } catch (SSLHandshakeException ssl) {
            p.tlsOk = false;
            p.errorKind = "tls_error";
            p.detail = "TLS handshake failed";
            p.totalMs = SystemClock.elapsedRealtime() - tStart;
        } catch (Throwable t) {
            p.tlsOk = false;
            p.errorKind = "net_error";
            String msg = t.getClass().getSimpleName();
            p.detail = "Resetting (" + msg + ")";
            p.totalMs = SystemClock.elapsedRealtime() - tStart;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return p;
    }

    private static void buildVerdict(DiagnosticsReport r, EndpointProbe gemini, EndpointProbe api,
            EndpointProbe control, EndpointProbe vivoAi, EndpointProbe vivoAigc) {
        String vivoNote = "";
        if (vivoAi != null && vivoAigc != null && (!vivoAi.tlsOk || !vivoAigc.tlsOk) && control.tlsOk) {
            vivoNote = "\n\nCould not reach one or more Vivo cloud photo services. Check your connection or open \"Tools\" → \"Offline Photo\"."
                    + (BuildFlavor.IS_LITE ? " In Lite, offline Vivo model preferences are available."
                    : " In Full, you can process photos offline via \"Reroute · Detail ×3\" or the local AI Eraser.");
        }
        if (!control.tlsOk && !gemini.tlsOk) {
            r.verdictTone = 2;
            r.verdictTitle = "No stable internet connection";
            r.verdictBody = "Even the baseline connectivity check failed (" + control.detail + "). Check mobile data, Wi-Fi, or current Private DNS (" + r.privateDnsHost + ").";
            return;
        }

        if ("geo_block".equals(gemini.errorKind) || "geo_block".equals(api.errorKind)) {
            int code = "geo_block".equals(gemini.errorKind) ? gemini.httpCode : api.httpCode;
            r.verdictTone = 2;
            r.verdictTitle = "Server-side regional restriction (HTTP " + code + ")";
            r.verdictBody = "Google servers declined the request for this region (code " + code + "). The app does not change region, system proxy, or certificates — make sure the service is officially supported in your region." + vivoNote;
            return;
        }

        if ("rate_limit".equals(gemini.errorKind) || "rate_limit".equals(api.errorKind)) {
            r.verdictTone = 1;
            r.verdictTitle = "Temporary rate limit (HTTP 429)";
            r.verdictBody = "Server responded, but is rate-limiting requests (HTTP 429). Try again later or switch between Wi-Fi and mobile data." + vivoNote;
            return;
        }

        if (r.dnsIssueSuspected || "dns_fail".equals(gemini.errorKind) || "dns_fail".equals(api.errorKind)) {
            r.verdictTone = 1;
            r.verdictTitle = "DNS name resolution failed";
            r.verdictBody = "Domains do not resolve properly via current system DNS (" + r.privateDnsHost + "). Try switching Private DNS to \"Auto\" or check your network settings." + vivoNote;
            return;
        }

        if (!gemini.tlsOk || !api.tlsOk) {
            String err = !gemini.tlsOk ? gemini.detail : api.detail;
            r.verdictTone = 2;
            r.verdictTitle = "Connection timed out or reset (" + err + ")";
            r.verdictBody = "Baseline internet check succeeded (" + control.detail + "), but connecting to AI servers failed (" + err + "). The issue is outside the app (network connection or system Private DNS). Try switching DNS to \"Auto\" or testing another network." + vivoNote;
            return;
        }

        r.verdictTone = vivoNote.isEmpty() ? 0 : 1;
        r.verdictTitle = vivoNote.isEmpty()
                ? "Servers respond properly · No conflicts"
                : "Gemini reachable · Vivo AI cloud unreachable";
        r.verdictBody = "Gemini Cloud (" + gemini.detail + ") and API (" + api.detail + ") are reachable. The app does not change region, system proxy, or certificates." + vivoNote;
    }

    private static String describeActiveTransport(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "No data";
            Network active = cm.getActiveNetwork();
            if (active == null) return "No active network";
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            if (caps == null) return "No data";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Mobile network";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
            return "Active connection";
        } catch (Throwable ignored) {
            return "No data";
        }
    }

    private static List<String> findDisabledAiPackages(Context ctx) {
        List<String> disabled = new ArrayList<String>();
        String[] pkgs = RomProfile.isColorOs(ctx)
                ? new String[]{
                        "com.google.android.googlequicksearchbox",
                        "com.google.android.gms",
                        "com.heytap.speechassist",
                        "com.coloros.speechassist"
                }
                : new String[]{
                        "com.google.android.googlequicksearchbox",
                        "com.google.android.gms",
                        "com.vivo.aiengine",
                        "com.vivo.ai.copilot"
                };
        PackageManager pm = ctx.getPackageManager();
        for (int i = 0; i < pkgs.length; i++) {
            try {
                PackageInfo pi = pm.getPackageInfo(pkgs[i], PackageManager.MATCH_DISABLED_COMPONENTS);
                if (pi != null && pi.applicationInfo != null && !pi.applicationInfo.enabled) {
                    disabled.add(pkgs[i]);
                }
            } catch (Throwable ignored) {
            }
        }
        return disabled;
    }

    private static void postProgress(final Callback cb, final String msg) {
        if (cb == null) return;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                cb.onProgress(msg);
            }
        });
    }

    private static void postComplete(final Callback cb, final DiagnosticsReport report) {
        if (cb == null) return;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                cb.onComplete(report);
            }
        });
    }
}
