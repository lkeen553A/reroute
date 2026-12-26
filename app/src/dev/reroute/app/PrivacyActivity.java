package dev.reroute.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import rikka.shizuku.Shizuku;

/** Read-only on entry, including when returning from Android or Shizuku. */
public final class PrivacyActivity extends Activity {
    private static final int BG = 0xff090b0e, CARD = 0xff13181e, LINE = 0xff222e36,
            TEXT = 0xfff3f6f8, SUB = 0xffa6b5c0, ON = 0xff34d399, ACCENT = 0xff6ee7b7, WARN = 0xfffbbf24;
    private static final int REQUEST = 8894;
    private boolean setup, busy;
    private int selected, y;
    private LinearLayout list, footer;
    private ScrollView scroll;
    private TextView primary, summary;
    private String progress;
    private final Shizuku.OnRequestPermissionResultListener listener = (code, grant) -> {
        if (code == REQUEST) runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            updateActions();
            toast(grant == PackageManager.PERMISSION_GRANTED
                    ? "Shizuku connected. Review your selection."
                    : "Permission denied. No changes made.");
        });
    };

    public static void open(Activity a, boolean setup) {
        a.startActivity(new Intent(a, PrivacyActivity.class).putExtra("setup", setup).putExtra("from_dashboard", a instanceof PrivacyActivity));
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout box(boolean row) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void add(LinearLayout parent, View v, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(gap);
        parent.addView(v, lp);
    }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    private TextView label(String t, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setLineSpacing(dp(2), 1f);
        return v;
    }
    private TextView action(String t, boolean filled, Runnable run) {
        TextView v = label(t, 15, filled ? BG : ACCENT, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(48));
        v.setPadding(dp(12), dp(10), dp(12), dp(10));
        v.setBackground(shape(filled ? ACCENT : 0xff142420, 16, filled ? 0 : 0xff264c40));
        v.setOnClickListener(x -> run.run());
        return v;
    }
    private void section(String title) { add(list, label(title, 14, ACCENT, true), 22); }
    private LinearLayout card() {
        LinearLayout l = box(false);
        l.setPadding(dp(16), dp(15), dp(16), dp(15));
        l.setBackground(shape(CARD, 20, LINE));
        add(list, l, 9);
        return l;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup = getIntent().getBooleanExtra("setup", false);
        if (state != null) {
            selected = state.getInt("checked");
            y = state.getInt("offset");
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().setDecorFitsSystemWindows(false);
        LinearLayout root = box(false);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets a = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(a.left, a.top, a.right, a.bottom);
            return insets;
        });
        LinearLayout bar = box(true);
        bar.setPadding(dp(14), dp(8), dp(14), dp(6));
        TextView back = action("‹", false, this::finish);
        back.setTextSize(28);
        back.setPadding(0, 0, 0, dp(3));
        back.setContentDescription("Back");
        bar.addView(back, dp(48), dp(48));
        TextView title = label(setup ? "Shizuku setup" : "Privacy & permissions", 19, TEXT, true);
        title.setPadding(dp(14), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        add(root, bar, 0);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = box(false);
        list.setPadding(dp(16), dp(6), dp(16), dp(22));
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        footer = box(false);
        footer.setPadding(dp(16), dp(8), dp(16), dp(12));
        if (setup) {
            summary = label("", 13, SUB, false);
            primary = action("", true, this::review);
            add(footer, summary, 0);
            add(footer, primary, 7);
            add(root, footer, 0);
            try { Shizuku.addRequestPermissionResultListener(listener); } catch (Throwable ignored) {}
        }
        setContentView(root);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("checked", selected);
        out.putInt("offset", scroll.getScrollY());
    }
    @Override protected void onDestroy() {
        if (setup) try { Shizuku.removeRequestPermissionResultListener(listener); } catch (Throwable ignored) {}
        super.onDestroy();
    }
    @Override protected void onResume() {
        super.onResume();
        rebuild();
    }
    private void rebuild() {
        int at = list.getChildCount() == 0 ? y : scroll.getScrollY();
        list.removeAllViews();
        if (setup) buildSetup(); else buildDashboard();
        scroll.post(() -> scroll.scrollTo(0, at));
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }
    private boolean granted(String key) { return checkSelfPermission("android.permission." + key) == PackageManager.PERMISSION_GRANTED; }
    private Uri appUri() { return Uri.fromParts("package", getPackageName(), null); }
    private void appDetails() { go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri())); }
    private void go(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException e) { toast("Open your device settings manually."); }
    }
    private void launchManager() {
        Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (i == null) i = ShizukuHelper.isShizukuInstalled(this)
                ? new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:moe.shizuku.privileged.api"))
                : new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"));
        go(i);
    }
    private void access(String name, boolean allowed, String reason, Runnable route) {
        row(name, allowed ? "Allowed" : "Off", allowed ? ON : SUB, reason, route);
    }
    private void row(String name, String status, int color, String reason, Runnable route) {
        LinearLayout l = card();
        LinearLayout line = box(true);
        line.addView(label(name, 16, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView chip = label(status, 12, color, true);
        chip.setMaxWidth(dp(124));
        chip.setPadding(dp(9), dp(4), dp(9), dp(4));
        chip.setBackground(shape((color & 0x00ffffff) | 0x17000000, 12, 0));
        chip.setGravity(Gravity.CENTER);
        line.addView(chip);
        add(l, line, 0);
        add(l, label(reason, 14, SUB, false), 8);
        TextView more = label("Manage  ›", 14, ACCENT, true);
        add(l, more, 9);
        l.setOnClickListener(v -> route.run());
    }

    private void buildDashboard() {
        add(list, label("Tap any card to review or revoke access in Android or Shizuku. This screen only reads your current settings.", 14, SUB, false), 4);
        add(list, action("Choose Shizuku actions", false, () -> open(this, true)), 13);
        section("Gestures & badges");
        GestureSetupCheck.State g = GestureSetupCheck.read(this);
        row("Gesture service", g.ready() ? "Active" : !g.readable ? "Unknown" : g.listed ? "Disconnected" : "Off",
                g.ready() ? ON : g.listed ? WARN : SUB,
                "Accessibility reads window events to remap the power button, double press, and badges. \"Ask Screen\" shares a screenshot with your selected assistant only when you trigger it.",
                () -> go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        access("Notification access", IconBadgeEngine.isNotificationListenerGranted(this),
                "Reads active notification counts locally to render live icon badges. Nothing leaves your device.",
                () -> go(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        access("Display over apps", OverlayPermission.granted(this),
                "Allows floating overlays such as the bottom bar trigger, edge volume slider, and lock-screen assistant launch.",
                () -> OverlayPermission.openSettings(this));
        section("Microphone & location");
        access("Microphone", granted("RECORD_AUDIO"),
                BuildFlavor.IS_LITE
                        ? "Used only for the microphone level test. Your assistant uses its own permission."
                        : "Required only if you use custom offline wake words, voice recorder, or microphone tests.",
                this::appDetails);
        boolean fine = granted("ACCESS_FINE_LOCATION"), coarse = granted("ACCESS_COARSE_LOCATION");
        row("Location", fine ? "Precise" : coarse ? "Approximate" : "Off",
                fine ? ON : coarse ? WARN : SUB,
                "Used strictly for on-demand GPS diagnostics and A-GPS tools. Gestures never need location.",
                this::appDetails);
        section("App & updates");
        access("Post notifications", getSystemService(NotificationManager.class).areNotificationsEnabled(),
                "Allows ServiceGuard status alerts and optional GitHub update notifications.",
                () -> go(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        access("Install APKs", getPackageManager().canRequestPackageInstalls(),
                "Lets Reroute pass downloaded GitHub updates or local APK/XAPK files to Android's package installer.",
                () -> go(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, appUri())));
        boolean exempt = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        row("Battery optimization", exempt ? "Exempt" : "Default", exempt ? ON : SUB,
                "Prevents OriginOS/ColorOS from suspending gesture interception in the background.",
                () -> go(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        section("System settings");
        access("Modify system settings", Settings.System.canWrite(this),
                "Optional permission for display/caffeine tweaks and system toggles.",
                () -> go(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, appUri())));
        access("Secure settings", granted("WRITE_SECURE_SETTINGS"),
                "WRITE_SECURE_SETTINGS enables Private DNS toggles, clock seconds, and assistant setting repairs without root.",
                this::secureInfo);
        ShizukuHelper.State state = ShizukuHelper.getState(this);
        row("Shizuku", stateText(state), state == ShizukuHelper.State.READY ? ON : SUB,
                "Optional ADB-level bridge for one-click setup, push unlocker, and safe debloating. Revoke anytime inside Shizuku.",
                this::launchManager);
        section("Network & privacy");
        boolean allowed = UpdateConsent.allowed(this);
        row("GitHub update checks",
                allowed ? "Allowed" : "Off", allowed ? ON : SUB,
                allowed ? "Tap to turn off automatic GitHub Releases update checks."
                        : "Update checks are turned off. Reroute makes zero background network connections.",
                () -> UpdateConsent.ask(this, this::rebuild));
        add(list, label("Zero telemetry: Reroute has no analytics, crash uploaders, or installation IDs. The network is only used for optional GitHub Releases update checks (and user-triggered AI model downloads or opening the DonationAlerts page if you tap it).", 14, SUB, false), 7);
    }

    private void secureInfo() {
        String cmd = "adb shell pm revoke " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("WRITE_SECURE_SETTINGS")
                .setMessage("Android has no standard toggle for this grant. Revoke it from a trusted PC via ADB:\n\n" + cmd)
                .setNegativeButton("Close", null);
        if (granted("WRITE_SECURE_SETTINGS")) {
            b.setPositiveButton("Copy", (dialog, which) ->
                    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("ADB", cmd)));
        }
        b.show();
    }

    private String stateText(ShizukuHelper.State s) {
        switch (s) {
            case NOT_INSTALLED: return "Not installed";
            case NOT_RUNNING: return "Stopped";
            case NO_PERMISSION: return "No access";
            default: return "Connected";
        }
    }

    private void buildSetup() {
        add(list, label("Select only the actions you want. Connecting Shizuku does not apply changes automatically. Unchecked items do not revoke earlier grants.", 14, SUB, false), 4);
        for (SetupPlan.Step step : SetupPlan.Step.values()) {
            if (step == SetupPlan.Step.SECURE) section("Reroute permissions");
            if (step == SetupPlan.Step.POWER) section("System actions");
            LinearLayout l = card();
            LinearLayout line = box(true);
            line.addView(label(step.en, 16, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
            CheckBox tick = new CheckBox(this);
            tick.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            tick.setChecked((selected & step.bit) != 0);
            tick.setClickable(false);
            tick.setFocusable(false);
            tick.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            line.addView(tick);
            add(l, line, 0);
            add(l, label(step.description, 14, SUB, false), 5);
            Runnable refresh = () -> {
                boolean checked = (selected & step.bit) != 0;
                tick.setChecked(checked);
                l.setBackground(shape(checked ? 0xff142620 : CARD, 20, checked ? ACCENT : LINE));
                l.setContentDescription(step.en + ". " + step.description);
                l.setStateDescription(checked ? "Selected" : "Not selected");
            };
            l.setOnClickListener(v -> {
                if (busy) return;
                selected ^= step.bit;
                refresh.run();
                updateActions();
            });
            refresh.run();
        }
        add(list, label("Microphone, location, notification reading, and APK install permissions are managed separately in Android.", 14, SUB, false), 18);
        updateActions();
    }

    private void updateActions() {
        if (!setup || primary == null) return;
        SetupPlan plan = new SetupPlan(selected);
        ShizukuHelper.State state = ShizukuHelper.getState(this);
        boolean need = plan.needsSecure(granted("WRITE_SECURE_SETTINGS"));
        String n = "Selected " + plan.size() + " / " + SetupPlan.Step.values().length;
        summary.setText(busy ? progress : need
                ? "The gesture service needs Secure Settings or manual activation in Android Accessibility."
                : stateText(state) + "   ·   " + n);
        summary.setTextColor(need ? WARN : SUB);
        primary.setEnabled(!busy && !need && plan.size() > 0);
        primary.setAlpha(primary.isEnabled() ? 1f : 0.52f);
        primary.setText(busy ? "Applying…" : plan.size() == 0 ? "Select actions"
                : state == ShizukuHelper.State.READY ? "Review selection"
                : state == ShizukuHelper.State.NOT_INSTALLED ? "Shizuku website ↗"
                : state == ShizukuHelper.State.NOT_RUNNING ? "Open Shizuku" : "Request Shizuku access");
    }

    private void review() {
        if (busy || selected == 0) return;
        ShizukuHelper.State state = ShizukuHelper.getState(this);
        if (state == ShizukuHelper.State.NO_PERMISSION) {
            ShizukuHelper.requestPermission(REQUEST);
            return;
        }
        if (state != ShizukuHelper.State.READY) { launchManager(); return; }
        SetupPlan plan = new SetupPlan(selected);
        if (plan.needsSecure(granted("WRITE_SECURE_SETTINGS"))) { updateActions(); return; }
        StringBuilder text = new StringBuilder();
        plan.run(step -> text.append("• ").append(step.en).append('\n'));
        if (plan.has(SetupPlan.Step.POWER) || plan.has(SetupPlan.Step.GOOGLE) || plan.has(SetupPlan.Step.SECURE)) {
            text.append("\nFuture automatic repairs will cover only the selected power and assistant settings. Other system values will stay untouched.");
        }
        if (plan.has(SetupPlan.Step.GESTURES)) {
            text.append("\n\nAccessibility grants access to window content and screenshots.");
        }
        new AlertDialog.Builder(this).setTitle("Apply selected actions?")
                .setMessage(text.toString().trim()).setNegativeButton("Back", null)
                .setPositiveButton("Apply", (dialog, which) -> apply(plan)).show();
    }

    private void apply(SetupPlan plan) {
        if (busy || plan.mask != selected || ShizukuHelper.configuring()) return;
        busy = true;
        progress = "Connecting…";
        updateActions();
        ShizukuHelper.runAutoConfigure(this, plan, new ShizukuHelper.AutoConfigCallback() {
            @Override public void onProgress(String msg) {
                if (isFinishing() || isDestroyed()) return;
                progress = msg;
                updateActions();
            }
            @Override public void onComplete(boolean ok, String msg) {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                updateActions();
                AlertDialog.Builder b = new AlertDialog.Builder(PrivacyActivity.this)
                        .setTitle(ok ? "Setup complete" : "Check results")
                        .setMessage(msg).setNegativeButton("Close", null);
                if (plan.has(SetupPlan.Step.GESTURES) && !GestureSetupCheck.read(PrivacyActivity.this).ready()) {
                    b.setPositiveButton("Accessibility", (dialog, which) -> go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                } else {
                    b.setPositiveButton("Review access", (dialog, which) -> {
                        if (!getIntent().getBooleanExtra("from_dashboard", false)) open(PrivacyActivity.this, false);
                        finish();
                    });
                }
                b.show();
            }
        });
    }
}
