package dev.reroute.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import static dev.reroute.app.EliteUiComponents.*;

final class ServiceGuardDialog {
    private final Activity host;
    private final float scale;
    private final Dialog dialog;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private TextView state, hint, history, alerts, notifyButton, version, previous, originHint;
    private TextView voiceState, testVoice, voiceSettings;
    private LinearLayout voiceBox;
    private boolean updating;
    private String centerVersion = "";
    private String centerDate = "";
    private String centerBefore = "";

    static void show(Activity host) {
        if (!host.isFinishing() && !host.isDestroyed()) new ServiceGuardDialog(host).open();
    }

    private ServiceGuardDialog(Activity activity) {
        host = activity;
        scale = activity.getResources().getDisplayMetrics().density;
        dialog = new Dialog(activity) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                ui.removeCallbacks(tick);
                if (focused && state != null) refresh();
            }
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
    }

    private int dp(int value) { return Math.round(value * scale); }
    private static String tr(String text) { return L10n.tr(text); }

    private LinearLayout group(LinearLayout parent) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        if (parent != null) {
            box.setPadding(dp(14), dp(12), dp(14), dp(12));
            box.setBackground(new MachinedGlassDrawable(scale, 16f, COL_WELL, COL_WELL,
                    0x22FFFFFF, 0x12FFFFFF, 0x06FFFFFF));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(10);
            parent.addView(box, lp);
        }
        return box;
    }

    private TextView text(LinearLayout box, String content, float size, int color, boolean bold) {
        TextView view = new TextView(host);
        view.setText(tr(content));
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(bold ? AppTypography.semiBold(host) : AppTypography.regular(host));
        view.setPadding(0, dp(2), 0, dp(3));
        view.setSaveEnabled(false);
        box.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    private TextView button(LinearLayout box, String label, boolean primary, Runnable click) {
        TextView view = GeminiDoctorDialog.makePill(host, scale, tr(label), primary);
        view.setMinHeight(dp(46));
        view.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(7);
        box.addView(view, lp);
        return view;
    }

    private void open() {
        Window w = dialog.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.70f);
        LinearLayout wrap = group(null);
        wrap.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout card = group(null);
        card.setBackground(new MachinedGlassDrawable(scale, 24f, COL_SOLID_SURFACE_TOP,
                COL_SOLID_SURFACE_BOT, COL_RIM_ACCENT, 0x22FFFFFF, 0x0CFFFFFF));
        card.setPadding(dp(16), dp(14), dp(16), dp(12));
        wrap.addView(card, new LinearLayout.LayoutParams(-1, -1));
        text(card, "ServiceGuard", 22, COL_INK, true).setAccessibilityHeading(true);
        text(card, "Gesture service  ·  On this phone only", 12, COL_CYAN_ICE, false)
                .setPadding(0, 0, 0, dp(14));
        ScrollView scroll = new ScrollView(host);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = group(null);
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout top = group(body);
        state = text(top, "", 16, COL_INK, true);
        hint = text(top, "", 13, COL_SECONDARY, false);
        hint.setMinLines(2);
        button(top, "Reroute access", true, this::accessibility);
        button(top, "Check service", false, () -> LocalServiceDialog.show(host));

        LinearLayout monitor = group(body);
        Switch toggle = new Switch(host);
        toggle.setText(tr("Watch for switch changes"));
        toggle.setTypeface(AppTypography.medium(host));
        toggle.setTextSize(15);
        toggle.setTextColor(COL_INK);
        toggle.setSwitchPadding(dp(8));
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setMinHeight(dp(44));
        toggle.setChecked(ServiceGuard.wanted(host));
        monitor.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
        alerts = text(monitor, "", 13, COL_SECONDARY, false);
        notifyButton = button(monitor, "Notification settings", false, () -> {
            try {
                host.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, host.getPackageName()));
            } catch (RuntimeException e) { unavailable(); }
        });
        toggle.setOnCheckedChangeListener((v, on) -> {
            if (updating) return;
            ServiceGuard.enable(host, on);
            if (on && !ServiceGuard.observing()) {
                updating = true;
                toggle.setChecked(false);
                updating = false;
                toast("Monitoring is unavailable. Check the service manually.");
            }
            refresh();
        });

        voiceBox = group(body);
        text(voiceBox, "Gemini voice panel", 15, COL_INK, true);
        voiceState = text(voiceBox, "", 13, COL_SECONDARY, false);
        testVoice = button(voiceBox, "Test Gemini", false, () -> {
            if (!ServiceGuard.observing() || !GoogleAssistPanel.selected(host)
                    || !ServiceGuard.canCheck(GestureSetupCheck.read(host), GeminiPowerService.isMasterEnabled(host))) {
                refresh();
                return;
            }
            GeminiPowerService.launchCheckedGemini(host, "doctor");
        });
        voiceSettings = button(voiceBox, "Assistant settings", true, () -> {
            try { host.startActivity(ServiceGuard.assistantSettings(host)); }
            catch (RuntimeException failure) { unavailable(); }
        });

        PackageInfo pc = ServiceGuard.center(host);
        if (pc != null || RomProfile.isOriginOs(host)) {
            LinearLayout center = group(body);
            text(center, "OriginOS diagnostics", 14, COL_INK, true);
            originHint = text(center, "", 13, COL_SECONDARY, false);
            text(center, "vivo Security Center", 13, COL_INK, true).setPadding(0, dp(9), 0, dp(2));
            version = text(center, "", 13, COL_SECONDARY, false);
            previous = text(center, "", 13, COL_CYAN_ICE, false);
            if (pc != null) {
                centerVersion = pc.versionName != null ? pc.versionName : Long.toString(pc.getLongVersionCode());
                if (ServiceGuard.plausibleCenterDate(pc.lastUpdateTime, System.currentTimeMillis())) {
                    centerDate = date(pc.lastUpdateTime);
                }
                centerBefore = ServiceGuard.rememberVersion(host, centerVersion);
            }
            renderVersion();
        }
        LinearLayout recent = group(body);
        text(recent, "Last switch-off", 14, COL_INK, true);
        history = text(recent, "", 13, COL_SECONDARY, false);
        button(recent, "Copy summary", false, this::copy);
        button(recent, "Clear ServiceGuard history", false, () -> {
            ServiceGuard.clearHistory(host);
            centerBefore = "";
            renderVersion();
            refresh();
        });
        button(card, "Close", false, dialog::dismiss);
        dialog.setContentView(wrap);
        dialog.setOnDismissListener(d -> ui.removeCallbacks(tick));
        L10n.show(dialog);
        w.setLayout(Math.min(host.getResources().getDisplayMetrics().widthPixels, dp(510)),
                Math.min(Math.round(host.getResources().getDisplayMetrics().heightPixels * .88f), dp(785)));
        refresh();
    }

    private void accessibility() {
        GestureSetupCheck.watchSettings(host);
        Intent target = ServiceGuard.accessSettings(host, true);
        try {
            host.startActivity(target);
        } catch (RuntimeException e) {
            if (Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(target.getAction())) {
                unavailable();
                return;
            }
            try { host.startActivity(ServiceGuard.accessSettings(host, false)); }
            catch (RuntimeException noSettings) { unavailable(); }
        }
    }

    private void toast(String message) { Toast.makeText(host, tr(message), Toast.LENGTH_SHORT).show(); }
    private void unavailable() { toast("Could not open settings"); }
    private static String date(long at) {
        return new SimpleDateFormat("dd.MM.yyyy  HH:mm:ss", Locale.ROOT).format(new Date(at));
    }

    private void renderVersion() {
        if (version == null) return;
        version.setText(centerVersion.isEmpty() ? tr("Version unavailable") : centerVersion
                + (centerDate.isEmpty() ? "" : "\n" + tr("Updated") + "  " + centerDate));
        previous.setVisibility(centerBefore.isEmpty() ? View.GONE : View.VISIBLE);
        if (!centerBefore.isEmpty()) previous.setText(tr("Previous version") + "  " + centerBefore);
    }

    private String historyText() {
        SharedPreferences p = ServiceGuard.prefs(host);
        long off = p.getLong("lost", 0), on = p.getLong("restored", 0);
        if (off <= 0) return tr("No switch-offs recorded yet.");
        return tr("Detected") + "  " + date(off) + "\n" + tr(p.getInt("kind", 0) == ServiceGuard.Watch.EMPTY
                ? "The enabled services list became empty." : "Reroute disappeared from the enabled services list.")
                + (p.getBoolean("early", false) ? "\n" + tr("Access was lost within 10 seconds of being enabled.") : "")
                + (on > 0 ? "\n" + tr("Enabled again") + "  " + date(on) : "");
    }

    private String originText(GestureSetupCheck.State s, boolean master) {
        if (!master) return tr("Monitoring is paused along with gestures.");
        if (!s.readable || s.global < 0) return tr(GestureSetupCheck.hint("unknown"));
        if (s.listed && !s.bound && s.global == 1) {
            return tr("Access is still enabled. Android hasn't connected the service yet. Tap ‘Check service’ in a few seconds.");
        }
        SharedPreferences p = ServiceGuard.prefs(host);
        if (p.getInt("kind", 0) == ServiceGuard.Watch.EMPTY) {
            return tr("Several services disappeared at the same time. Check their switches in Accessibility. The reason is unknown.");
        }
        if (p.getBoolean("early", false)) {
            return tr("Access was lost shortly after activation. If you didn't change the switch, copy the summary for vivo support.");
        }
        return tr("If gestures stopped working after an update, compare Security Center versions. Timing alone can't identify the cause.");
    }

    private void copy() {
        GestureSetupCheck.State s = GestureSetupCheck.read(host);
        boolean master = GeminiPowerService.isMasterEnabled(host);
        long remaining = ServiceGuard.canCheck(s, master) ? ServiceGuard.remainingMs() : -1;
        String report = "ServiceGuard · " + AppUpdateManager.getCurrentVersionName(host)
                + "\nAndroid " + android.os.Build.VERSION.RELEASE + " · " + android.os.Build.MODEL
                + "\nSwitch=" + s.status() + " · master=" + master
                + " · observer=" + ServiceGuard.observing()
                + "\n" + ServiceGuard.voiceSummary()
                + " · check10s=" + (remaining == 0 ? "stable" : remaining > 0 ? "checking" : "pending")
                + (centerVersion.isEmpty() ? "" : "\nvivo SafeCenter " + centerVersion
                        + (centerDate.isEmpty() ? "" : " · " + centerDate))
                + "\n" + historyText();
        toast(SettingsBackupHelper.copyToClipboard(host, "ServiceGuard", report)
                ? "Summary copied" : "Failed to copy");
    }

    private void renderVoice(boolean ready) {
        voiceBox.setVisibility(ready && ServiceGuard.observing() ? View.VISIBLE : View.GONE);
        if (voiceBox.getVisibility() != View.VISIBLE) return;
        boolean selected = GoogleAssistPanel.selected(host);
        GeminiRecovery.Result result = ServiceGuard.voiceResult();
        boolean suggest = result == GeminiRecovery.Result.SUGGEST;
        String message;
        if (!selected) message = "Google is not confirmed as the default assistant in Android. ServiceGuard does not change your assistant.";
        else if (suggest) message = "Two requests went unanswered. To reconnect Google, select None in assistant settings, then select Google again.";
        else if (result == GeminiRecovery.Result.MISSED) message = "The panel didn't appear. Try calling Gemini again.";
        else if (result == GeminiRecovery.Result.PANEL) message = ServiceGuard.voiceMonitor().repeated()
                ? "The Gemini panel appeared on retry." : "The Gemini panel opened.";
        else if (result == GeminiRecovery.Result.AUDIO_ONLY) message = "The microphone was active. The panel wasn't confirmed.";
        else message = "If a launch is missed, ServiceGuard can retry once. After two failures within 5 minutes it will prompt you to reconnect Google.";
        update(voiceState, tr(message));
        voiceState.setTextColor(!selected || suggest ? COL_LED_AMBER : COL_SECONDARY);
        testVoice.setVisibility(selected ? View.VISIBLE : View.GONE);
        voiceSettings.setVisibility(!selected || suggest ? View.VISIBLE : View.GONE);
    }

    private void refresh() {
        ui.removeCallbacks(tick);
        if (!dialog.isShowing() || host.isFinishing() || host.isDestroyed()) return;
        if (dialog.getWindow() != null) {
            GestureSetupCheck.State s = GestureSetupCheck.read(host);
            boolean master = GeminiPowerService.isMasterEnabled(host);
            boolean ready = ServiceGuard.canCheck(s, master);
            renderVoice(ready);
            long remaining = ready ? ServiceGuard.remainingMs() : -1;
            String code = GestureSetupCheck.result(s);
            String title = !master ? "Gestures paused" : remaining > 0 ? "Checking the service connection…"
                    : remaining == 0 ? "Connection stable" : ready ? "Service connected" : !s.readable || s.global < 0
                    ? "Status unavailable" : s.listed ? "Service disconnected" : "Service switched off";
            update(state, tr(title));
            state.setTextColor(remaining > 0 ? COL_CYAN_ICE : ready ? COL_LED_GREEN : COL_LED_AMBER);
            update(hint, !master ? tr("Enable Reroute gestures on Home.")
                    : remaining > 0 ? String.format(Locale.ROOT, tr("Time left: %d s"), (remaining + 999) / 1000)
                    : remaining == 0 ? tr("The service stayed connected for 10 seconds. Try your gestures on the home screen.")
                    : ready ? tr("Check whether Reroute receives Android events.")
                    : s.readable && !s.listed && s.global >= 0
                    ? tr("If you turned the service off yourself, no action is needed. To restore gestures, tap ‘Reroute access’.")
                    : tr(GestureSetupCheck.hint(s.global < 0 ? "unknown" : code)));
            if (originHint != null) update(originHint, originText(s, master));
            boolean on = ServiceGuard.wanted(host);
            boolean blocked = on && !ServiceGuard.canNotify(host);
            update(alerts, tr(!on ? "Monitor the gesture service and Gemini launches. If anything breaks, ServiceGuard will tell you what to do."
                    : !ServiceGuard.observing() ? "Monitoring is unavailable. Check the service manually."
                    : !master ? "Monitoring is paused along with gestures."
                    : blocked ? "Notifications are disabled. Events are only shown here."
                    : "ServiceGuard will try to recover gestures while the service stays connected. If Accessibility is disabled, re-enable it manually."));
            notifyButton.setVisibility(blocked ? View.VISIBLE : View.GONE);
            update(history, historyText());
        }
        if (dialog.getWindow() != null && dialog.getWindow().getDecorView().hasWindowFocus()) {
            long left = ServiceGuard.remainingMs();
            ui.postDelayed(tick, left > 0 ? Math.max(100L, Math.min(1000L, left)) : 1200L);
        }
    }

    private void update(TextView view, String text) {
        if (!text.contentEquals(view.getText())) view.setText(text);
    }
}
