package dev.reroute.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 6-Step Real-Time "Gemini Doctor" Diagnostic & 1-Tap Self-Heal Modal
 * + Live Trigger History viewer (last 8 gesture/button invocations).
 */
public final class GeminiDoctorDialog {

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final class CheckItem {
        final String title;
        final String detail;
        final int state; // 0 = ok, 1 = warn, 2 = error

        CheckItem(String title, String detail, int state) {
            this.title = title;
            this.detail = detail;
            this.state = state;
        }
    }

    private GeminiDoctorDialog() {
    }

    public static void show(final Activity activity, final Runnable onAfterRepair) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final float dp = activity.getResources().getDisplayMetrics().density;
        final boolean modern = EliteUiComponents.isModernShellActive();

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.70f);
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    dialog.getWindow().getAttributes().setBlurBehindRadius(36);
                } catch (Throwable ignored) {
                }
            }
        }

        LinearLayout outer = new LinearLayout(activity);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dpInt(dp, 16), dpInt(dp, 16), dpInt(dp, 16), dpInt(dp, 16));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dpInt(dp, 18), dpInt(dp, 18), dpInt(dp, 18), dpInt(dp, 16));
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, modern ? EliteUiComponents.COL_HERO_RADIUS_DP : 22f,
                EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                modern ? EliteUiComponents.COL_RIM_ACCENT : 0x488AB4F8, 0x1EFFFFFF, 0x0AFFFFFF
        ));

        // Header
        LinearLayout hdr = new LinearLayout(activity);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        if (modern) {
            hdr.addView(new EliteUiComponents.ChromaticSquircleIconView(
                    activity, EliteUiComponents.ICON_READINESS_SHIELD, 38, EliteUiComponents.PAL_EMERALD));
        } else {
            hdr.addView(new EliteUiComponents.MonochromeIconWell(
                    activity, EliteUiComponents.ICON_READINESS_SHIELD, 38, true));
        }

        LinearLayout hdrTxt = new LinearLayout(activity);
        hdrTxt.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        hLp.setMargins(dpInt(dp, 12), 0, 0, 0);
        hdrTxt.setLayoutParams(hLp);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText("Diagnostics");
        AppTypography.applyModalTitle(tvTitle);
        tvTitle.setTextSize(17f);
        hdrTxt.addView(tvTitle);

        final TextView tvSummary = new TextView(activity);
        tvSummary.setText("Checking services and connection…");
        tvSummary.setTextSize(11.5f);
        tvSummary.setTypeface(AppTypography.regular(activity));
        tvSummary.setTextColor(EliteUiComponents.COL_SECONDARY);
        hdrTxt.addView(tvSummary);
        hdr.addView(hdrTxt);
        card.addView(hdr);

        // Checks container
        final LinearLayout checksBox = new LinearLayout(activity);
        checksBox.setOrientation(LinearLayout.VERTICAL);
        checksBox.setPadding(dpInt(dp, 12), dpInt(dp, 10), dpInt(dp, 12), dpInt(dp, 10));
        checksBox.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, 16f, EliteUiComponents.COL_WELL, EliteUiComponents.COL_WELL,
                0x1AFFFFFF, 0x0CFFFFFF, 0x05FFFFFF
        ));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.setMargins(0, dpInt(dp, 12), 0, dpInt(dp, 8));
        checksBox.setLayoutParams(cbLp);
        card.addView(checksBox);

        DetailSection passed = new DetailSection(activity, "Passed checks");
        LinearLayout passedBox = new LinearLayout(activity);
        passedBox.setOrientation(LinearLayout.VERTICAL);
        passed.addDetail(passedBox);
        passed.setVisibility(View.GONE);
        card.addView(passed);

        DetailSection history = new DetailSection(activity, "Gesture log");
        final LinearLayout histBox = new LinearLayout(activity);
        histBox.setOrientation(LinearLayout.VERTICAL);
        history.addDetail(histBox);
        card.addView(history);
        DetailSection restore = new DetailSection(activity, "Restore");
        restore.addText("Re-apply system settings for Google, gesture service, and update notifications.");
        card.addView(restore);

        final Runnable[] runScanHolder = new Runnable[1];

        TextView btnTest = makePill(activity, dp, "Launch Gemini", false);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(activity, v);
                dialog.dismiss();
                GeminiPowerService.launchCheckedGemini(activity, "doctor");
            }
        });
        final TextView btnRepair = makePill(activity, dp, "Restore", true);
        btnRepair.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        btnRepair.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(activity, v);
                btnRepair.setEnabled(false);
                btnRepair.setText("Restoring...");
                tvSummary.setText("Restoring settings…");
                EXEC.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            TriggerActivity.ensureSystemSettingsIfPermitted(activity);
                            VoiceAssistInvoker.thawGoogleAssistant(activity);
                            KeepAliveShieldService.syncState(activity);
                            UpdateNotificationHelper.ensureChannel(activity);
                            UpdateNotificationHelper.schedulePeriodicAlarm(activity);
                            RerouteWidgetProvider.requestUpdate(activity);
                            Thread.sleep(380L);
                        } catch (Throwable ignored) {
                        }
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing() || activity.isDestroyed()) return;
                                btnRepair.setEnabled(true);
                                btnRepair.setText("Restore");
                                if (onAfterRepair != null) {
                                    onAfterRepair.run();
                                }
                                if (runScanHolder[0] != null) {
                                    runScanHolder[0].run();
                                }
                                restore.setExpanded(false);
                            }
                        });
                    }
                });
            }
        });
        restore.addDetail(btnRepair);
        LinearLayout btnBar = new LinearLayout(activity);
        btnBar.setGravity(Gravity.CENTER_VERTICAL);
        btnBar.setPadding(0, dpInt(dp, 6), 0, 0);
        btnBar.addView(btnTest, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
        TextView btnClose = makePill(activity, dp, "Close", true);
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        closeLp.setMarginStart(dpInt(dp, 8));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose, closeLp);
        card.addView(btnBar);

        runScanHolder[0] = new Runnable() {
            @Override
            public void run() {
                populateTriggerHistory(activity, dp, histBox);
                checksBox.removeAllViews();
                checksBox.setVisibility(View.GONE);
                passed.setVisibility(View.GONE);
                tvSummary.setText("Checking services and connection…");

                EXEC.execute(new Runnable() {
                    @Override
                    public void run() {
                        final List<CheckItem> items = runDiagnostic(activity.getApplicationContext());
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                                    return;
                                }
                                checksBox.removeAllViews();
                                passedBox.removeAllViews();
                                int okCount = 0;
                                for (CheckItem item : items) {
                                    LinearLayout destination = item.state == 0 ? passedBox : checksBox;
                                    if (item.state == 0) okCount++;
                                    if (destination.getChildCount() != 0) {
                                        View divider = new View(activity);
                                        divider.setBackgroundColor(0x14FFFFFF);
                                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, (int) dp));
                                        lp.setMargins(0, dpInt(dp, 7), 0, dpInt(dp, 7));
                                        destination.addView(divider, lp);
                                    }
                                    destination.addView(buildCheckRow(activity, dp, item));
                                }
                                checksBox.setVisibility(okCount == items.size() ? View.GONE : View.VISIBLE);
                                passed.setVisibility(okCount == 0 ? View.GONE : View.VISIBLE);
                                tvSummary.setText(okCount == items.size()
                                        ? "All checks passed" : "Passed " + okCount + " of " + items.size());
                                tvSummary.setTextColor(okCount == items.size()
                                        ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                            }
                        });
                    }
                });
            }
        };

        outer.addView(card);
        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(outer);
        dialog.setContentView(sv);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
        }
        L10n.show(dialog);
        runScanHolder[0].run();
    }

    private static List<CheckItem> runDiagnostic(Context ctx) {
        List<CheckItem> out = new ArrayList<>();

        // 1. Google App installed & enabled
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageInfo("com.google.android.googlequicksearchbox", 0);
            int state = pm.getApplicationEnabledSetting("com.google.android.googlequicksearchbox");
            boolean enabled = state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    && state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    && pi.applicationInfo != null && pi.applicationInfo.enabled;
            String ver = pi.versionName != null ? pi.versionName : "?";
            if (ver.length() > 14) ver = ver.substring(0, 14);
            if (enabled) {
                out.add(new CheckItem("Google App", "Installed version " + ver, 0));
            } else {
                out.add(new CheckItem("Google App (Gemini)", "Frozen/disabled by system — unfreeze it", 2));
            }
        } catch (Throwable t) {
            out.add(new CheckItem("Google App (Gemini)", "Google App package not found", 2));
        }

        // 2. VoiceInteractionService binding
        boolean visOk = GoogleAssistPanel.selected(ctx);
        if (visOk) {
            boolean missing = ServiceGuard.voiceResult() == GeminiRecovery.Result.SUGGEST;
            out.add(new CheckItem("Voice service", missing
                    ? "Google is selected, but the overlay failed to appear twice. Open ServiceGuard."
                    : "Google is selected in Android", missing ? 1 : 0));
        } else if (ChatGptPowerSession.isChatGptService(ctx)) {
            out.add(new CheckItem("Voice service", "ChatGPT selected. Google is required for screen search.", 0));
        } else {
            out.add(new CheckItem("Voice service", "Check Google selection for screen search", 1));
        }

        // 3. Accessibility service live
        boolean a11yAlive = GeminiPowerService.instance != null;
        boolean masterOn = GeminiPowerService.isMasterEnabled(ctx);
        if (a11yAlive && masterOn) {
            out.add(new CheckItem("Gesture service", "Working", 0));
        } else if (!masterOn) {
            out.add(new CheckItem("Gesture service", "Paused. Enable gestures on Home.", 1));
        } else {
            out.add(new CheckItem("Gesture service", "Enable Reroute in Accessibility", 2));
        }

        // 4. WRITE_SECURE_SETTINGS & Shizuku
        boolean hasWss = ctx.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
        boolean shizOk = ShizukuHelper.isBinderAlive() && ShizukuHelper.hasPermission();
        if (hasWss) {
            out.add(new CheckItem("System permissions", "Write granted" + (shizOk ? " · Shizuku online" : ""), 0));
        } else if (shizOk) {
            out.add(new CheckItem("System permissions", "Run auto-setup via Shizuku", 1));
        } else {
            out.add(new CheckItem("System permissions", "No WRITE_SECURE_SETTINGS (needs Shizuku / ADB)", 1));
        }

        boolean overlay = OverlayPermission.granted(ctx);
        out.add(new CheckItem(OverlayPermission.TITLE,
                overlay ? "Allowed" : OverlayPermission.guidance(RomProfile.isOriginOs(ctx)), overlay ? 0 : 1));

        // 5. Network + Private DNS + TCP 443 latency
        String dnsMode = "";
        String dnsHost = "";
        try {
            dnsMode = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
            dnsHost = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
        } catch (Throwable ignored) {
        }
        long ghMs = probeTcp443("api.github.com", 2400);
        long googleMs = probeTcp443("www.google.com", 2400);
        if (ghMs >= 0 && googleMs >= 0) {
            String dnsNote = ("hostname".equalsIgnoreCase(dnsMode) && dnsHost != null && !dnsHost.isEmpty())
                    ? (" · DoT: " + dnsHost.trim()) : "";
            out.add(new CheckItem("Network, DNS & API", "GitHub " + ghMs + " ms · Google " + googleMs + " ms" + dnsNote, 0));
        } else if ("hostname".equalsIgnoreCase(dnsMode) && dnsHost != null && !dnsHost.isEmpty()) {
            out.add(new CheckItem("Network, DNS & API", "Failed with your DoT (" + dnsHost.trim() + ") — check DNS", 2));
        } else {
            out.add(new CheckItem("Network, DNS & API",
                    "GitHub: " + (ghMs >= 0 ? ghMs + " ms" : "timeout")
                            + " · Google: " + (googleMs >= 0 ? googleMs + " ms" : "timeout"), 1));
        }

        // 6. OTA Push Notification Health
        String notifErr = UpdateNotificationHelper.getNotificationBlockReason(ctx);
        if (notifErr == null) {
            out.add(new CheckItem("Update notifications", "Allowed", 0));
        } else {
            out.add(new CheckItem("OTA update notifications", notifErr, 1));
        }

        return out;
    }

    private static long probeTcp443(String host, int timeoutMs) {
        long t0 = System.currentTimeMillis();
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress(host, 443), timeoutMs);
            return Math.max(1L, System.currentTimeMillis() - t0);
        } catch (Throwable ignored) {
            return -1L;
        } finally {
            if (s != null) {
                try {
                    s.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static View buildCheckRow(Context ctx, float dp, CheckItem item) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(ctx);
        int dotCol = item.state == 0 ? EliteUiComponents.COL_LED_GREEN
                : (item.state == 1 ? EliteUiComponents.COL_LED_AMBER : EliteUiComponents.COL_LED_RED);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(dotCol);
        dot.setBackground(gd);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dpInt(dp, 8), dpInt(dp, 8));
        dLp.setMargins(0, 0, dpInt(dp, 10), 0);
        dot.setLayoutParams(dLp);
        row.addView(dot);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvT = new TextView(ctx);
        tvT.setText(item.title);
        tvT.setTextSize(13f);
        tvT.setTypeface(AppTypography.medium(ctx));
        tvT.setTextColor(EliteUiComponents.COL_INK);
        col.addView(tvT);

        TextView tvD = new TextView(ctx);
        tvD.setText(item.detail);
        tvD.setTextSize(11f);
        tvD.setTypeface(AppTypography.regular(ctx));
        tvD.setTextColor(item.state == 0 ? EliteUiComponents.COL_SECONDARY : dotCol);
        tvD.setPadding(0, dpInt(dp, 1), 0, 0);
        col.addView(tvD);

        row.addView(col);
        return row;
    }

    private static String sourceLabel(String source) {
        switch (source) {
            case "power_hold": return "Power hold";
            case "back_tap": return "Back tap";
            case "bottom_pill": return "Bottom bar";
            case "home_live":
            case "home_voice": return "Home";
            case "tile_voice": return "Shade";
            case "widget": return "Widget";
            case "wallet_double": return "Double press";
            default: return source;
        }
    }

    private static void populateTriggerHistory(Context ctx, float dp, LinearLayout box) {
        box.removeAllViews();
        List<GeminiPowerService.TriggerLogEntry> hist = GeminiPowerService.getRecentTriggerHistory();
        if (hist.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText("No gestures recorded in this session yet.");
            empty.setTextSize(11f);
            empty.setTextColor(EliteUiComponents.COL_TERTIARY);
            box.addView(empty);
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        int limit = Math.min(5, hist.size());
        for (int i = 0; i < limit; i++) {
            GeminiPowerService.TriggerLogEntry e = hist.get(i);
            TextView tv = new TextView(ctx);
            String action = e.action;
            for (int j = 0; j < GeminiPowerService.TRIGGER_ACTION_LABELS.length; j++) {
                if (GeminiPowerService.TRIGGER_ACTION_LABELS[j].equals(action)) {
                    action = InfoModalsHelper.shortActionName(j);
                    break;
                }
            }
            tv.setText(fmt.format(new Date(e.timeMs)) + "  " + action
                    + (e.source.isEmpty() ? "" : " · " + sourceLabel(e.source)));
            tv.setTextSize(12.5f);
            tv.setTypeface(AppTypography.medium(ctx));
            tv.setTextColor(i == 0 ? EliteUiComponents.COL_INK : EliteUiComponents.COL_SECONDARY);
            tv.setPadding(0, i == 0 ? 0 : dpInt(dp, 3), 0, 0);
            box.addView(tv);
        }
    }

    static TextView makePill(Context ctx, float dp, String text, boolean primary) {
        TextView btn = new TextView(ctx);
        btn.setText(text);
        AppTypography.applyButtonLabel(btn, 13f);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dpInt(dp, 16), dpInt(dp, 10), dpInt(dp, 16), dpInt(dp, 10));
        if (primary) {
            btn.setTextColor(EliteUiComponents.COL_CTA_INK);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(999f);
            gd.setColor(EliteUiComponents.COL_CTA_BG);
            btn.setBackground(gd);
        } else {
            btn.setTextColor(EliteUiComponents.COL_PLATINUM);
            btn.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                    dp, 999f, EliteUiComponents.COL_WELL, EliteUiComponents.COL_WELL,
                    0x22FFFFFF, 0x10FFFFFF, 0x06FFFFFF
            ));
        }
        btn.setClickable(true);
        EliteUiComponents.attachPressPhysics(btn, 0.96f);
        return btn;
    }

    private static int dpInt(float dp, float v) {
        return (int) (v * dp + 0.5f);
    }
}
