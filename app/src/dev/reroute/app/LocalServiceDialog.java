package dev.reroute.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Local-only snapshot. No analytics, settings changes, raw system messages or export. */
final class LocalServiceDialog {
    private final Activity host;
    private final float density;
    private final Dialog dialog;
    private final LinearLayout content;

    static void show(Activity host) {
        if (!host.isFinishing() && !host.isDestroyed()) new LocalServiceDialog(host).open();
    }

    private LocalServiceDialog(Activity host) {
        this.host = host;
        density = host.getResources().getDisplayMetrics().density;
        dialog = new Dialog(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        content = column();
    }

    private void open() {
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.7f);
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout card = column();
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(density, 24f,
                EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                EliteUiComponents.COL_RIM_ACCENT, 0x1EFFFFFF, 0x0AFFFFFF));
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        TextView title = label(card, "Gestures and app stops", 18, EliteUiComponents.COL_INK, true);
        title.setAccessibilityHeading(true);
        label(card, "On this device only · Reroute does not send or save these results", 12,
                EliteUiComponents.COL_SECONDARY, false);
        ScrollView scroll = new ScrollView(host);
        scroll.addView(content);
        scroll.setSaveEnabled(false);
        card.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1f));
        TextView close = GeminiDoctorDialog.makePill(host, density, L10n.tr("Close"), true);
        close.setOnClickListener(v -> dialog.dismiss());
        card.addView(close, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout wrap = column();
        wrap.setPadding(dp(12), dp(12), dp(12), dp(12));
        wrap.addView(card);
        dialog.setContentView(wrap);
        window.setLayout(Math.min(host.getResources().getDisplayMetrics().widthPixels, dp(510)), -2);
        LinearLayout live = column();
        content.addView(live);
        label(live, "Checking the service connection…", 14, EliteUiComponents.COL_INK, false);
        LinearLayout history = column();
        content.addView(history);
        content.setPadding(0, dp(6), 0, dp(14));
        GeminiPowerService before = GeminiPowerService.instance;
        int sequence = before == null ? 0 : before.ownWindowSequence();
        L10n.show(dialog);
        // Observe the actual Android window event from opening this dialog, without
        // injecting gestures, reading window contents or assuming that silence means a crash.
        content.postDelayed(() -> {
            if (!visible()) return;
            live.removeAllViews();
            GeminiPowerService current = GeminiPowerService.instance;
            boolean arrived = current != null && current == before && current.ownWindowSequence() != sequence;
            if (current != null && current == before && GeminiPowerService.isMasterEnabled(host)) {
                current.recordWindowProbe(arrived);
            }
            showLive(live, current, arrived);
        }, 1200L);
        android.content.Context app = host.getApplicationContext();
        new Thread(() -> {
            List<LocalExitHistory.Entry> exits = LocalExitHistory.read(app);
            host.runOnUiThread(() -> {
                if (visible()) showExits(history, exits);
            });
        }, "Reroute-LocalHistory").start();
    }

    private boolean visible() {
        return dialog.isShowing() && !host.isFinishing() && !host.isDestroyed();
    }

    private void showLive(LinearLayout box, GeminiPowerService svc, boolean received) {
        GestureSetupCheck.State access = GestureSetupCheck.read(host);
        String code = GestureSetupCheck.result(access);
        if (!GeminiPowerService.isMasterEnabled(host)) {
            status(box, "Gestures", "Paused in Reroute", false);
        } else if (svc == null || !access.ready()) {
            status(box, "Accessibility", GestureSetupCheck.hint(code), false);
        } else {
            boolean ready = svc.gestureProfileReady();
            status(box, "Gesture service", !ready ? "Connected. Event configuration is still unconfirmed."
                    : received ? "Received an event from this window"
                    : "Connected. No window event confirmed. Try checking again.", ready && received);
            String voice = svc.localVoiceResult();
            if (!voice.isEmpty()) status(box, "Hold power · Gemini", voice, svc.sawGoogleVoiceWindow());
            AppVoiceInput mic = svc.appVoiceInput();
            if (!mic.result().isEmpty()) status(box, mic.lastWasLive() ? "Gemini Live" : "Gemini with microphone",
                    mic.result(), mic.confirmed());
            if (svc.gesturesExcluded()) {
                status(box, "Gestures", "Gestures are paused for the current app", false);
            } else {
                if (GeminiPowerService.isPrefEnabled(host, GeminiPowerService.PREF_BACK_TAP_CTS, false)) {
                    boolean active = svc.rearSensorReceiving();
                    status(box, "Back tap", active ? "Sensor is reporting data" : "No recent sensor signal", active);
                }
                if (GeminiPowerService.isPrefEnabled(host, GeminiPowerService.PREF_BOTTOM_PILL_CTS, false)) {
                    boolean active = svc.pillAttached();
                    status(box, "Bottom bar", svc.pillHidden() ? "Hidden by display rules"
                            : active ? "Visible on screen" : "Window attachment unconfirmed", active && !svc.pillHidden());
                }
            }
        }
        try {
            ActivityManager am = host.getSystemService(ActivityManager.class);
            PowerManager pm = host.getSystemService(PowerManager.class);
            boolean restricted = am.isBackgroundRestricted();
            boolean exempt = pm.isIgnoringBatteryOptimizations(host.getPackageName());
            status(box, "Android background activity", restricted ? "Android restricts background activity"
                    : exempt ? "Reroute is exempt from battery optimization"
                    : "Battery optimization applies", !restricted && exempt);
        } catch (RuntimeException unavailable) {
            status(box, "Android background activity", "Status unavailable", false);
        }
        if (RomProfile.isOriginOs(host)) {
            boolean overlay = OverlayPermission.granted(host);
            status(box, "Floating windows", overlay ? "Allowed" : "Check access to launch over the lock screen", overlay);
            label(box, "In OriginOS, check Auto-start and background power usage for Reroute. You can keep your current launcher.",
                    13, EliteUiComponents.COL_SECONDARY, false);
        }
    }

    private void showExits(LinearLayout box, List<LocalExitHistory.Entry> exits) {
        box.setPadding(0, dp(12), 0, 0);
        label(box, "Reroute stops in the past 24 hours", 15, EliteUiComponents.COL_INK, true).setAccessibilityHeading(true);
        if (exits == null || exits.isEmpty()) {
            label(box, exits == null ? "Android did not provide the app stop history" : "No entries in the available Android history",
                    13, EliteUiComponents.COL_SECONDARY, false);
            return;
        }
        SimpleDateFormat time = new SimpleDateFormat("dd.MM  HH:mm:ss", Locale.ROOT);
        for (LocalExitHistory.Entry entry : exits) {
            label(box, time.format(new Date(entry.time)), 12, EliteUiComponents.COL_PLATINUM, true);
            label(box, LocalExitHistory.label(entry.reason), 14, EliteUiComponents.COL_INK, false);
        }
        label(box, "Android keeps a limited history. A process stop alone does not mean Accessibility was disabled.",
                12, EliteUiComponents.COL_SECONDARY, false);
    }

    private void status(LinearLayout box, String title, String detail, boolean ok) {
        label(box, title, 14, EliteUiComponents.COL_INK, true);
        label(box, detail, 13, ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER, false);
    }

    private TextView label(LinearLayout box, String text, int size, int color, boolean emphasis) {
        TextView view = new TextView(host);
        view.setText(L10n.tr(text));
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(emphasis ? AppTypography.medium(host) : AppTypography.regular(host));
        view.setPadding(0, dp(emphasis ? 9 : 3), 0, 0);
        view.setGravity(Gravity.START);
        view.setSaveEnabled(false);
        box.addView(view);
        return view;
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private int dp(int value) { return Math.round(density * value); }
}
