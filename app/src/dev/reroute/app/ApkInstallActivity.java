package dev.reroute.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import rikka.shizuku.Shizuku;

/** File selection is separate from the user's explicit decision to install this exact snapshot. */
public final class ApkInstallActivity extends ToolPage {
    static final String APK = "application/vnd.android.package-archive";
    private final String resultAction = "dev.reroute.app.INSTALL." + UUID.randomUUID();
    private static final int PICK = 42;
    private static final String PREFS = "reroute_installer";
    private static final String KEY_METHOD = "method";
    private static final String KEY_DEFAULT_PROMPTED = "default_prompt_shown";
    private static final String STATE_CONSUMED = "consumed_incoming";
    private static final int MINT = 0xff34d399, PALE = 0xffcbd5e1;

    private LinearLayout content;
    private LinearLayout defaultBannerHost;
    private TextView status, pick, quick, secondaryAction, system, fallback, methodHint;
    private ProgressBar progress;
    private InstallerPackage current, permissionTarget;
    private volatile boolean closed;
    private volatile int session = -1;
    private boolean busy, registered, handedOff, awaitingDefaultClear, consumedIncoming, pendingDefaultLock;
    private int method;
    private static final String[] METHODS = {"Auto", "Shizuku", "Android"};

    private static final class DefaultHandlerInfo {
        final InstallerPolicy.DefaultState state;
        final String packageName;
        final String label;
        final boolean oemPriorityLocked;
        final boolean bundlesDefault;

        DefaultHandlerInfo(InstallerPolicy.DefaultState state, String packageName, String label,
                           boolean oemPriorityLocked, boolean bundlesDefault) {
            this.state = state;
            this.packageName = packageName;
            this.label = label;
            this.oemPriorityLocked = oemPriorityLocked;
            this.bundlesDefault = bundlesDefault;
        }
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!alive() || !resultAction.equals(i.getAction()) || session < 0
                    || i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != session) return;
            int value = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (value == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null && open(confirm)) return;
                abandon(session);
                failed("Android did not open the confirmation dialog.");
            } else if (value == PackageInstaller.STATUS_SUCCESS) {
                success();
            } else if (value == PackageInstaller.STATUS_FAILURE_ABORTED) {
                session = -1;
                waitForWork(false, "Installation cancelled.", COL_MUTED);
            } else {
                failed(ShizukuHelper.formatInstallErrorRu(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)));
            }
        }
    };

    private final Shizuku.OnRequestPermissionResultListener permissionListener = (code, grant) -> {
        if (code != ShizukuHelper.SHIZUKU_REQ_CODE) return;
        runOnUiThread(() -> {
            if (!alive()) return;
            if (pendingDefaultLock) {
                pendingDefaultLock = false;
                if (grant == PackageManager.PERMISSION_GRANTED) applyDefaultInstallerViaShizuku(true);
                else toast("Shizuku permission was denied.");
                return;
            }
            InstallerPackage selected = permissionTarget;
            permissionTarget = null;
            if (selected == null || selected != current) return;
            waitForWork(false, "", COL_MUTED);
            if (grant == PackageManager.PERMISSION_GRANTED) runShizukuInstall(selected, method == 0);
            else message("Shizuku access was denied. You can still install via Android.", COL_AMBER);
        });
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        consumedIncoming = saved != null && saved.getBoolean(STATE_CONSUMED, false);
        method = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_METHOD, 0);
        if (method < 0 || method >= METHODS.length) method = 0;
        page("Reroute Installer");
        body.getChildAt(0).setOnClickListener(v -> {
            if (isTaskRoot()) startActivity(new Intent(this, InfoActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
        defaultBannerHost = new LinearLayout(this);
        defaultBannerHost.setOrientation(LinearLayout.VERTICAL);
        body.addView(defaultBannerHost, new LinearLayout.LayoutParams(-1, -2));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        body.addView(content, new LinearLayout.LayoutParams(-1, -2));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(MINT));
        progress.setVisibility(View.GONE);
        body.addView(progress, new LinearLayout.LayoutParams(-1, dp(12)));
        status = label("", 13, COL_MUTED);
        status.setVisibility(View.GONE);
        pick = action("Choose file", this::openPicker);
        pick.setGravity(Gravity.CENTER);
        ShizukuHelper.requestBinderAsync(this);
        try { Shizuku.addRequestPermissionResultListener(permissionListener); } catch (RuntimeException ignored) {}
        IntentFilter filter = new IntentFilter(resultAction);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
        registered = true;
        empty();
        refreshDefaultInstallerBanner();
        if (!consumedIncoming) {
            receive(getIntent());
        }
        maybePromptDefaultInstallerOnFirstOpen();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(STATE_CONSUMED, consumedIncoming);
    }

    @Override protected void onResume() {
        super.onResume();
        DefaultHandlerInfo info = inspectDefaultHandler();
        refreshDefaultInstallerBanner(info);
        if (awaitingDefaultClear) {
            awaitingDefaultClear = false;
            if (info.state == InstallerPolicy.DefaultState.CHOOSER) {
                launchDefaultChooserProbe();
            } else if (info.state == InstallerPolicy.DefaultState.IS_DEFAULT) {
                toast("Reroute Installer is now your default APK installer.");
            }
        }
    }

    private TextView text(LinearLayout parent, String value, int sp, int color, boolean bold) {
        TextView t = makeLabel(value, sp, color);
        if (bold) t.setTypeface(AppTypography.bold(this));
        t.setPadding(0, dp(3), 0, dp(3));
        parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private LinearLayout header() {
        LinearLayout box = cardIn(content);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff122b25, 0xff0d181a, 0xff090d11});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), 0xff27564a);
        box.setBackground(bg);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        return box;
    }

    // ---------------- Default APK Installer Detection & Switcher ----------------

    private DefaultHandlerInfo inspectDefaultHandler() {
        try {
            PackageManager pm = getPackageManager();
            Intent probe = new Intent(Intent.ACTION_VIEW);
            probe.setDataAndType(UpdateFileProvider.getDefaultProbeUri(), APK);
            probe.addCategory(Intent.CATEGORY_DEFAULT);
            ResolveInfo ri = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
            String pkg = ri != null && ri.activityInfo != null ? ri.activityInfo.packageName : null;
            String act = ri != null && ri.activityInfo != null ? ri.activityInfo.name : null;
            InstallerPolicy.DefaultState state = InstallerPolicy.classifyDefaultHandler(getPackageName(), pkg, act);
            boolean oemPriorityLocked = state == InstallerPolicy.DefaultState.OTHER_DEFAULT
                    && ri != null && ri.priority > 0;
            String label = "System installer";
            if (ri != null && pkg != null && state == InstallerPolicy.DefaultState.OTHER_DEFAULT) {
                try {
                    CharSequence appName = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                    if (appName != null && appName.length() > 0) label = appName.toString().trim();
                } catch (RuntimeException | PackageManager.NameNotFoundException ignored) {
                    label = pkg;
                }
            }
            boolean bundlesDefault = false;
            try {
                Intent xapkProbe = new Intent(Intent.ACTION_VIEW);
                xapkProbe.setDataAndType(UpdateFileProvider.getDefaultProbeUri(), "application/x-xapk");
                xapkProbe.addCategory(Intent.CATEGORY_DEFAULT);
                ResolveInfo rx = pm.resolveActivity(xapkProbe, PackageManager.MATCH_DEFAULT_ONLY);
                bundlesDefault = rx != null && rx.activityInfo != null
                        && getPackageName().equals(rx.activityInfo.packageName);
            } catch (RuntimeException ignored) {}
            return new DefaultHandlerInfo(state, pkg, label, oemPriorityLocked, bundlesDefault);
        } catch (RuntimeException e) {
            return new DefaultHandlerInfo(InstallerPolicy.DefaultState.CHOOSER, null, "System installer", false, false);
        }
    }

    private void refreshDefaultInstallerBanner() {
        refreshDefaultInstallerBanner(inspectDefaultHandler());
    }

    private void refreshDefaultInstallerBanner(DefaultHandlerInfo info) {
        if (defaultBannerHost == null) return;
        defaultBannerHost.removeAllViews();
        ShizukuHelper.State shizukuState = ShizukuHelper.getState(this);
        boolean shizukuReady = shizukuState == ShizukuHelper.State.READY;
        boolean shizukuNeedsPerm = shizukuState == ShizukuHelper.State.NO_PERMISSION;
        boolean shizukuInstalled = shizukuState != ShizukuHelper.State.NOT_INSTALLED;

        if (info.state == InstallerPolicy.DefaultState.IS_DEFAULT) {
            LinearLayout pill = cardIn(defaultBannerHost);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xff0f241f);
            bg.setStroke(dp(1), 0xff245446);
            bg.setCornerRadius(dp(16));
            pill.setBackground(bg);
            pill.setPadding(dp(14), dp(10), dp(14), dp(10));
            text(pill, "✓  Default APK & bundle installer on this device", 13, MINT, true);
            if (shizukuReady) {
                text(pill, "Shizuku active · 1-tap installs with zero OEM security checks.", 12, PALE, false);
                TextView restoreBtn = actionIn(pill, "Restore stock installer", () -> applyDefaultInstallerViaShizuku(false));
                restoreBtn.setGravity(Gravity.CENTER);
            } else if (shizukuInstalled) {
                text(pill, "Shizuku is stopped · start Shizuku to install in 1 tap without OEM checks.", 12, COL_AMBER, false);
                TextView openShizuku = actionIn(pill, "Open Shizuku  ↗", this::openShizukuApp);
                openShizuku.setGravity(Gravity.CENTER);
            }
            return;
        }

        if (info.oemPriorityLocked) {
            LinearLayout banner = cardIn(defaultBannerHost);
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xff132723, 0xff0d1519});
            bg.setCornerRadius(dp(18));
            bg.setStroke(dp(1), 0xff2c6354);
            banner.setBackground(bg);
            banner.setPadding(dp(16), dp(14), dp(16), dp(14));

            if (shizukuReady) {
                text(banner, "✓  Shizuku direct install active (zero OEM checks)", 14, MINT, true);
                String note = info.bundlesDefault
                        ? "XAPK / APKS / APKM bundles open directly here. This ROM locks raw .apk taps to its system priority=1 installer without Root/Device Owner — use Share → Reroute Installer or Choose file here to skip all OEM security checks."
                        : "This ROM locks raw .apk taps to its system priority=1 installer without Root/Device Owner. Lock XAPK/APKS/APKM bundles below, and use Share → Reroute Installer or Choose file here to skip all OEM security checks.";
                text(banner, note, 12, PALE, false);
                if (!info.bundlesDefault) {
                    TextView lockBundles = primaryActionIn(banner, "Set default for XAPK / APKS / APKM (Shizuku)",
                            () -> triggerShizukuDefaultLock(true));
                    lockBundles.setGravity(Gravity.CENTER);
                } else {
                    TextView restoreBtn = actionIn(banner, "Reset bundle defaults",
                            () -> applyDefaultInstallerViaShizuku(false));
                    restoreBtn.setGravity(Gravity.CENTER);
                }
            } else if (shizukuNeedsPerm) {
                text(banner, "Enable zero-check installs via Shizuku", 15, Color.WHITE, true);
                text(banner, "Grant Shizuku access so Reroute Installer installs APK/XAPK/APKS/APKM directly in 1 tap without OEM security checks.",
                        13, PALE, false);
                TextView permBtn = primaryActionIn(banner, "Grant Shizuku access",
                        () -> triggerShizukuDefaultLock(true));
                permBtn.setGravity(Gravity.CENTER);
            } else {
                text(banner, "Start Shizuku for zero-check installs", 15, Color.WHITE, true);
                text(banner, "This ROM locks raw .apk taps to " + info.label + " (priority=1). Start Shizuku and open files via Share → Reroute Installer or Choose file here to install in 1 tap without OEM security prompts.",
                        13, PALE, false);
                if (shizukuInstalled) {
                    TextView shzBtn = primaryActionIn(banner, "Open Shizuku  ↗", this::openShizukuApp);
                    shzBtn.setGravity(Gravity.CENTER);
                }
            }
            return;
        }

        LinearLayout banner = cardIn(defaultBannerHost);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff132723, 0xff0d1519});
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xff2c6354);
        banner.setBackground(bg);
        banner.setPadding(dp(16), dp(14), dp(16), dp(14));

        if (shizukuReady || shizukuNeedsPerm) {
            text(banner, "Replace " + info.label + " as default", 15, Color.WHITE, true);
            text(banner, "Lock Reroute Installer as the default APK & bundle handler via Shizuku so files from Telegram, Chrome, and Files open straight here without stock OEM checks.",
                    13, PALE, false);
            TextView lockBtn = primaryActionIn(banner,
                    shizukuReady ? "Set as default now (Shizuku)" : "Grant Shizuku & set as default",
                    () -> triggerShizukuDefaultLock(true));
            lockBtn.setGravity(Gravity.CENTER);
            TextView manualBtn = actionIn(banner, "Manual system settings  ↗",
                    () -> {
                        if (info.state == InstallerPolicy.DefaultState.CHOOSER) launchDefaultChooserProbe();
                        else openStockInstallerDefaults(info);
                    });
            manualBtn.setGravity(Gravity.CENTER);
        } else if (info.state == InstallerPolicy.DefaultState.CHOOSER) {
            text(banner, "Set Reroute Installer as default", 15, Color.WHITE, true);
            text(banner, "Tap below and choose Reroute Installer → Always so APK, XAPK, APKS, and APKM files open directly here instead of the stock installer.",
                    13, PALE, false);
            TextView btn = primaryActionIn(banner, "Set as default now", this::launchDefaultChooserProbe);
            btn.setGravity(Gravity.CENTER);
            if (shizukuInstalled) {
                TextView shzBtn = actionIn(banner, "Open Shizuku (for zero-prompt installs)  ↗", this::openShizukuApp);
                shzBtn.setGravity(Gravity.CENTER);
            }
        } else {
            text(banner, "Replace " + info.label + " as default", 15, Color.WHITE, true);
            text(banner, "APK files currently open in " + info.label + ". Start Shizuku to replace it in 1 tap, or clear its defaults manually in Settings.",
                    13, PALE, false);
            if (shizukuInstalled) {
                TextView shzBtn = primaryActionIn(banner, "Start Shizuku to replace in 1 tap  ↗", this::openShizukuApp);
                shzBtn.setGravity(Gravity.CENTER);
            }
            TextView clearBtn = actionIn(banner, "Manual: Clear " + info.label + " defaults  ↗",
                    () -> openStockInstallerDefaults(info));
            clearBtn.setGravity(Gravity.CENTER);
        }
    }

    private void openShizukuApp() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (launch != null && open(launch)) return;
        toast("Install or open Shizuku, then return to Reroute Installer.");
    }

    private void triggerShizukuDefaultLock(boolean enable) {
        if (busy) return;
        ShizukuHelper.State st = ShizukuHelper.getState(this);
        if (st == ShizukuHelper.State.NO_PERMISSION) {
            pendingDefaultLock = enable;
            ShizukuHelper.requestPermission(ShizukuHelper.SHIZUKU_REQ_CODE);
            return;
        }
        applyDefaultInstallerViaShizuku(enable);
    }

    private void applyDefaultInstallerViaShizuku(boolean enable) {
        if (busy) return;
        waitForWork(true, enable ? "Setting Reroute Installer as default…" : "Restoring stock installer…", COL_MUTED);
        new Thread(() -> {
            String err = ShizukuHelper.setDefaultInstallerViaShizuku(getApplicationContext(), enable);
            runOnUiThread(() -> {
                if (!alive()) return;
                waitForWork(false, "", COL_MUTED);
                DefaultHandlerInfo updated = inspectDefaultHandler();
                refreshDefaultInstallerBanner(updated);
                if (err.isEmpty()) {
                    toast(enable ? "Reroute Installer is now your default APK & bundle installer!"
                            : "Stock system installer restored.");
                } else if (err.startsWith("OEM_PRIORITY_LOCKED_BUNDLES_OK:")) {
                    toast("XAPK / APKS / APKM locked to Reroute Installer!");
                } else if (err.startsWith("OEM_PRIORITY_LOCKED:")) {
                    message("This ROM locks raw .apk to its priority=1 system installer (needs Root/Device Owner). Use Share → Reroute Installer or Choose file here for zero-check Shizuku installs.", COL_AMBER);
                } else {
                    message("Could not lock default via Shizuku: " + err, COL_AMBER);
                }
            });
        }, "RerouteDefaultInstaller").start();
    }

    private void maybePromptDefaultInstallerOnFirstOpen() {
        if (current != null || busy) return;
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (prefs.getBoolean(KEY_DEFAULT_PROMPTED, false)) return;
        DefaultHandlerInfo info = inspectDefaultHandler();
        if (info.state == InstallerPolicy.DefaultState.IS_DEFAULT
                || (info.oemPriorityLocked && info.bundlesDefault)) {
            prefs.edit().putBoolean(KEY_DEFAULT_PROMPTED, true).apply();
            return;
        }
        prefs.edit().putBoolean(KEY_DEFAULT_PROMPTED, true).apply();
        ShizukuHelper.State st = ShizukuHelper.getState(this);
        boolean canUseShizuku = st == ShizukuHelper.State.READY || st == ShizukuHelper.State.NO_PERMISSION;
        String msg = info.oemPriorityLocked && canUseShizuku
                ? "This ROM locks raw .apk taps to its system priority=1 installer without Root/Device Owner.\n\nSet Reroute Installer as default for XAPK / APKS / APKM bundles via Shizuku? For .apk files, use Share → Reroute Installer or Choose file here for zero-check Shizuku installs."
                : canUseShizuku
                ? "Lock Reroute Installer as your default APK/XAPK/APKS/APKM installer via Shizuku?\n\nFiles from Telegram, Chrome, and File Managers will open straight here with zero stock OEM checks. You can restore the stock installer anytime."
                : info.state == InstallerPolicy.DefaultState.CHOOSER
                ? "Would you like to set Reroute Installer as your phone's default APK/XAPK/APKS/APKM installer?\n\nIn the next dialog, select Reroute Installer → Always."
                : "Your phone currently opens APK files with " + info.label + ".\n\nStart Shizuku to replace it in 1 tap (or use Share → Reroute Installer on priority-locked ROMs).";
        createDarkDialog("Use Reroute Installer by default?", msg, null,
                canUseShizuku ? "Set via Shizuku" : "Set as default", () -> {
            if (!alive()) return;
            if (canUseShizuku) triggerShizukuDefaultLock(true);
            else if (info.state == InstallerPolicy.DefaultState.CHOOSER) launchDefaultChooserProbe();
            else openStockInstallerDefaults(info);
        }, "Not now").show();
    }

    private void openStockInstallerDefaults(DefaultHandlerInfo info) {
        if (info.packageName == null || info.packageName.isEmpty()) {
            launchDefaultChooserProbe();
            return;
        }
        awaitingDefaultClear = true;
        Uri pkgUri = Uri.parse("package:" + info.packageName);
        if (Build.VERSION.SDK_INT >= 31) {
            Intent byDefault = new Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, pkgUri);
            if (open(byDefault)) {
                toast("Tap \"Clear defaults\" / disable \"Open supported links\", then press Back.");
                return;
            }
        }
        Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri);
        if (open(details)) {
            toast("Open \"Open by default\" → \"Clear defaults\", then press Back.");
            return;
        }
        awaitingDefaultClear = false;
        open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
    }

    private void launchDefaultChooserProbe() {
        Intent probe = new Intent(Intent.ACTION_VIEW);
        probe.setDataAndType(UpdateFileProvider.getDefaultProbeUri(), APK);
        probe.addCategory(Intent.CATEGORY_DEFAULT);
        probe.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(probe);
        } catch (RuntimeException e) {
            toast("Open any .apk file in your file manager and pick Reroute Installer → Always.");
        }
    }

    // ---------------- Screens ----------------

    private void empty() {
        content.removeAllViews();
        quick = secondaryAction = system = fallback = null;
        LinearLayout box = header();
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.ic_reroute_installer);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(68), dp(68));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(12);
        box.addView(mark, lp);
        text(box, "Install apps", 20, Color.WHITE, true).setGravity(Gravity.CENTER);
        text(box, "APK   ·   XAPK   ·   APKS   ·   APKM", 13, MINT, true).setGravity(Gravity.CENTER);
        TextView intro = text(box, "Inspect version, size, signature, and permissions before installing.", 14, PALE, false);
        intro.setPadding(0, dp(10), 0, dp(12));
        intro.setGravity(Gravity.CENTER);
        TextView choose = primaryActionIn(box, "Choose file", this::openPicker);
        choose.setGravity(Gravity.CENTER);
        pick.setVisibility(View.GONE);

        LinearLayout help = cardIn(content);
        text(help, "From Messengers & Files", 16, Color.WHITE, true);
        text(help, "Tap any APK/XAPK/APKS/APKM file (or tap Share → Reroute Installer) to inspect and install directly here without stock OEM bloat.", 14, COL_MUTED, false);
        text(help, "How it works", 16, Color.WHITE, true).setPadding(0, dp(14), 0, dp(3));
        text(help, "In \"Auto\" mode, Reroute Installer installs directly via Shizuku when running (1 tap, zero stock prompt) and claims Android 14+ update ownership so future updates stay fast.", 14, COL_MUTED, false);
    }

    private void showPackage(InstallerPackage p) {
        current = p;
        content.removeAllViews();
        quick = secondaryAction = system = fallback = null;
        LinearLayout box = header();
        InstallerArchive a = p.archive;
        boolean hasInstalled = p.installed != null;
        InstallerPolicy.InstallKind installKind = InstallerPolicy.classifyInstallKind(
                p.blocked != null, hasInstalled,
                hasInstalled ? p.installed.getLongVersionCode() : -1L,
                p.info.getLongVersionCode());

        String kindLabel;
        switch (installKind) {
            case BLOCKED: kindLabel = "CANNOT INSTALL"; break;
            case NEW_INSTALL: kindLabel = "INSTALL"; break;
            case ALREADY_INSTALLED: kindLabel = "ALREADY INSTALLED"; break;
            default: kindLabel = "UPDATE"; break;
        }
        text(box, a.type + "   /   " + kindLabel, 11, MINT, true).setLetterSpacing(.08f);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(9), 0, dp(8));
        box.addView(row);
        ImageView icon = new ImageView(this);
        if (p.icon != null) icon.setImageDrawable(p.icon); else icon.setImageResource(R.mipmap.ic_reroute_installer);
        row.addView(icon, dp(52), dp(52));
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        title.setPadding(dp(12), 0, 0, 0);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        text(title, p.name, 19, Color.WHITE, true).setMaxLines(2);
        text(title, p.info.packageName, 12, PALE, false).setTextIsSelectable(true);
        View rule = new View(this);
        rule.setBackgroundColor(0x335ca1c9);
        box.addView(rule, -1, dp(1));

        String verLine = installKind == InstallerPolicy.InstallKind.UPDATE
                ? "Version   " + p.previous + "  →  " + p.version
                : installKind == InstallerPolicy.InstallKind.ALREADY_INSTALLED
                ? "Version   " + p.version + "  (same version installed)"
                : "Version   " + p.version;
        TextView version = text(box, verLine, 14, Color.WHITE, true);
        version.setPadding(0, dp(12), 0, dp(4));
        String size = a.bytes < 1048576L ? Math.max(1, a.bytes / 1024) + " KB"
                : String.format(Locale.getDefault(), "%.1f MB", a.bytes / 1048576d);
        int minSdk = p.info.applicationInfo.minSdkVersion;
        int targetSdk = p.info.applicationInfo.targetSdkVersion;
        String sdkMeta = targetSdk > 0 ? ("API " + minSdk + "+ · target " + targetSdk) : ("API " + minSdk + "+");
        text(box, size + "   ·   APKs: " + a.files.length + "   ·   " + sdkMeta, 13, PALE, false);
        if (a.skipped > 0) text(box, "Skipped splits for other devices: " + a.skipped, 13, COL_MUTED, false);
        if (p.blocked == null) text(box, hasInstalled ? "Signature matches installed version"
                : a.files.length > 1 ? "All split signatures verified" : "APK signature verified", 13, MINT, false);
        if (p.signerSha256 != null && !p.signerSha256.isEmpty()) {
            String shortFp = p.signerSha256.length() > 26
                    ? p.signerSha256.substring(0, 17) + "…" + p.signerSha256.substring(p.signerSha256.length() - 8)
                    : p.signerSha256;
            TextView fpRow = actionIn(box, "Signer SHA-256   " + shortFp + "   Copy", () -> {
                android.content.ClipboardManager cm =
                        (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("APK Signer SHA-256", p.signerSha256));
                    toast("Signer SHA-256 copied to clipboard");
                }
            });
            fpRow.setTextSize(12f);
            fpRow.setTypeface(AppTypography.monoSemiBold(this));
        }
        String permissions = "Permissions   " + p.permissions.size() + (p.added == 0 ? "" : "   ·   new " + p.added);
        if (p.permissions.isEmpty()) text(box, "No permissions requested", 14, PALE, false);
        else actionIn(box, permissions + "    ›", () -> showPermissions(p));

        if (p.blocked == null) {
            LinearLayout actions = cardIn(content);
            Intent launchExisting = installKind == InstallerPolicy.InstallKind.ALREADY_INSTALLED
                    && !p.info.packageName.equals(getPackageName())
                    ? getPackageManager().getLaunchIntentForPackage(p.info.packageName) : null;

            if (launchExisting != null) {
                // Already at the exact same versionCode: offer Open app first so users aren't forced into a reinstall loop.
                quick = primaryActionIn(actions, "Open app", () -> open(launchExisting));
                secondaryAction = actionIn(actions, "Reinstall anyway", () -> installSelected(p));
                secondaryAction.setGravity(Gravity.CENTER);
                secondaryAction.setFilterTouchesWhenObscured(true);
            } else {
                String cta = installKind == InstallerPolicy.InstallKind.NEW_INSTALL ? "Install"
                        : installKind == InstallerPolicy.InstallKind.ALREADY_INSTALLED ? "Reinstall"
                        : "Update";
                quick = primaryActionIn(actions, cta, () -> installSelected(p));
            }
            system = actionIn(actions, methodTitle(), () -> showDarkPicker("Install method",
                    Arrays.asList("Auto · Shizuku first, else Android", "Shizuku only", "Android system dialog"), index -> {
                        if (busy || current != p || index < 0 || index >= METHODS.length) return;
                        method = index;
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(KEY_METHOD, index).apply();
                        system.setText(methodTitle());
                        updateMethodHint(p);
                        message("", COL_MUTED);
                    }));
            for (TextView button : new TextView[]{quick, system}) {
                button.setGravity(Gravity.CENTER);
                button.setFilterTouchesWhenObscured(true);
            }
            if (a.files.length == 1) {
                fallback = actionIn(actions, "Open in system installer", () -> nativeFallback(p));
                fallback.setFilterTouchesWhenObscured(true);
                fallback.setVisibility(View.GONE);
            }
            methodHint = text(actions, "", 13, COL_MUTED, false);
            methodHint.setPadding(0, dp(12), 0, dp(2));
            updateMethodHint(p);
        }
        pick.setVisibility(View.VISIBLE);
        pick.setText("Choose another file");
        waitForWork(false, p.blocked, COL_CORAL);
    }

    private String methodTitle() {
        return "Install method   ·   " + METHODS[method] + "    ›";
    }

    private boolean directUpdate(InstallerPackage p) {
        if (method != 0 || Build.VERSION.SDK_INT < 31 || p.installed == null || p.blocked != null
                || !AppUpdateManager.canInstallPackages(this)) return false;
        try {
            InstallSourceInfo source = getPackageManager().getInstallSourceInfo(p.info.packageName);
            return InstallerPolicy.supportsDirectUpdate(Build.VERSION.SDK_INT, p.info.applicationInfo.targetSdkVersion,
                    p.installed.getLongVersionCode(), p.info.getLongVersionCode(), getPackageName(), p.info.packageName,
                    source.getInstallingPackageName(), Build.VERSION.SDK_INT >= 34 ? source.getUpdateOwnerPackageName() : null);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return false;
        }
    }

    private void updateMethodHint(InstallerPackage p) {
        if (method == 1) {
            methodHint.setText("Installs directly via Shizuku with dev.reroute.app ownership (no stock OEM dialog).");
        } else if (method == 2) {
            methodHint.setText("Uses Android's PackageInstaller session with update ownership requested on Android 14+.");
        } else if (ShizukuHelper.getState(this) == ShizukuHelper.State.READY) {
            methodHint.setText("Shizuku is ready — tapping Install/Update installs directly in 1 tap with zero OEM security checks.");
        } else if (directUpdate(p)) {
            methodHint.setText("Eligible for direct update without an extra Android confirmation dialog.");
        } else if (ShizukuHelper.isShizukuInstalled(this)) {
            methodHint.setText("Shizuku is currently stopped — Android/OEM dialog will open. Start Shizuku for 1-tap installs without Vivo/OEM checks.");
        } else {
            methodHint.setText("Uses Shizuku automatically when running; otherwise uses Android's PackageInstaller.");
        }
    }

    private void installSelected(InstallerPackage p) {
        if (busy || !hasWindowFocus() || current != p || p.blocked != null) return;
        if (method == 2) {
            commitSystem(p, false);
        } else if (method == 1) {
            prepareShizukuOrFallback(p, false);
        } else {
            // Auto mode: prefer Shizuku when running (instant, zero stock Vivo/Google prompt, retains attribution).
            // Otherwise use directUpdate() if eligible, else PackageInstaller.Session with update ownership.
            prepareShizukuOrFallback(p, true);
        }
    }

    private void showPermissions(InstallerPackage p) {
        TextView list = makeLabel(android.text.TextUtils.join("\n\n", p.permissions), 14, PALE);
        list.setTextIsSelectable(true);
        createDarkDialog("Requested permissions", p.added > 0 ? "New permissions are marked with \"+\"." : null,
                list, null, null, "Close").show();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!busy && permissionTarget == null) {
            consumedIncoming = false;
            setIntent(i);
            receive(i);
        }
    }

    private void receive(Intent i) {
        if (i == null || busy) return;
        if (InstallerPolicy.shouldIgnoreLaunchIntent(i.getFlags(), i.getAction())) return;
        try {
            Uri uri = Intent.ACTION_SEND.equals(i.getAction()) ? i.getParcelableExtra(Intent.EXTRA_STREAM) : i.getData();
            if (uri == null) uri = i.getData();
            ClipData clip = i.getClipData();
            if (uri == null && clip != null && clip.getItemCount() > 0) uri = clip.getItemAt(0).getUri();
            if (UpdateFileProvider.isDefaultProbeUri(uri)) {
                consumedIncoming = true;
                setIntent(new Intent(Intent.ACTION_MAIN));
                refreshDefaultInstallerBanner();
                toast("Reroute Installer selected! If you tapped \"Always\", it is now your default.");
                return;
            }
            if (uri != null && ("content".equals(uri.getScheme()) || "file".equals(uri.getScheme()))) {
                consumedIncoming = true;
                // Clear intent immediately so reopening from Recents / rotation never loops back into Reinstall.
                setIntent(new Intent(Intent.ACTION_MAIN));
                prepare(uri);
            } else if (uri != null || i.getAction() != null) {
                message("Save the file and select it from Reroute Installer.", COL_AMBER);
            }
        } catch (RuntimeException badInput) {
            message("Could not read file link.", COL_CORAL);
        }
    }

    private void openPicker() {
        if (busy) return;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            picker.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                    Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"));
        } catch (RuntimeException ignored) {}
        try { startActivityForResult(picker, PICK); }
        catch (RuntimeException unavailable) {
            try { startActivityForResult(picker.setAction(Intent.ACTION_GET_CONTENT), PICK); }
            catch (RuntimeException e) { toast("Could not open file picker."); }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent i) {
        super.onActivityResult(request, result, i);
        if (request == PICK && result == RESULT_OK && i != null && !busy) {
            consumedIncoming = false;
            setIntent(i);
            receive(i);
        }
    }

    private InputStream openIncomingStream(Uri uri) throws IOException {
        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            if (path == null || path.isEmpty()) throw new FileNotFoundException("Empty file path.");
            File f = new File(path);
            if (!f.isFile() || !f.canRead()) throw new FileNotFoundException("Cannot read file.");
            return new FileInputStream(f);
        }
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("Failed to open file.");
        return in;
    }

    private void prepare(Uri uri) {
        discard();
        content.removeAllViews();
        text(header(), "Inspecting package…", 18, Color.WHITE, true);
        pick.setVisibility(View.GONE);
        waitForWork(true, "Checking contents, version, and signature.", COL_MUTED);
        new Thread(() -> {
            File dir = null;
            try {
                dir = InstallerArchive.newDir(getCacheDir());
                InstallerArchive snapshot;
                try (InputStream input = openIncomingStream(uri)) {
                    snapshot = InstallerArchive.stage(dir, input, Build.SUPPORTED_ABIS,
                            getResources().getDisplayMetrics().densityDpi, () -> closed);
                }
                InstallerPackage p = new InstallerPackage(getPackageManager(), snapshot);
                runOnUiThread(() -> {
                    if (!alive() || closed) InstallerArchive.clear(snapshot.dir);
                    else showPackage(p);
                });
            } catch (Exception e) {
                InstallerArchive.clear(dir);
                String reason = e instanceof IOException && !(e instanceof FileNotFoundException)
                        ? e.getMessage() : "Could not open package. Save the file and pick it again.";
                runOnUiThread(() -> {
                    if (!alive()) return;
                    content.removeAllViews();
                    text(header(), "Could not verify file", 18, Color.WHITE, true);
                    pick.setVisibility(View.VISIBLE);
                    pick.setText("Choose another file");
                    waitForWork(false, reason, COL_CORAL);
                });
            }
        }, "RerouteInstallerCheck").start();
    }

    private void prepareShizukuOrFallback(InstallerPackage p, boolean allowAndroidFallback) {
        if (busy || p != current) return;
        waitForWork(true, "Preparing installation…", COL_MUTED);
        new Thread(() -> {
            if (!ShizukuHelper.isBinderAlive()) ShizukuHelper.waitForBinderSync(getApplicationContext(), 1200L);
            ShizukuHelper.State state = ShizukuHelper.getState(getApplicationContext());
            runOnUiThread(() -> {
                if (!alive() || current != p) return;
                waitForWork(false, "", COL_MUTED);
                if (state == ShizukuHelper.State.READY) {
                    runShizukuInstall(p, allowAndroidFallback);
                } else if (allowAndroidFallback) {
                    commitSystem(p, directUpdate(p));
                } else if (state == ShizukuHelper.State.NO_PERMISSION) {
                    permissionTarget = p;
                    message("Approve Reroute access in Shizuku.", COL_AMBER);
                    ShizukuHelper.requestPermission(ShizukuHelper.SHIZUKU_REQ_CODE);
                } else {
                    message("Start Shizuku or switch install method to \"Auto\".", COL_AMBER);
                }
            });
        }, "RerouteInstallerCheckService").start();
    }

    private void runShizukuInstall(InstallerPackage p, boolean allowAndroidFallback) {
        if (!alive() || current != p || busy) return;
        waitForWork(true, "Installing via Shizuku…", COL_MUTED);
        new Thread(() -> {
            String error;
            try { error = ShizukuHelper.installConfirmedApks(getApplicationContext(), p.archive.files); }
            catch (Exception e) { error = "Could not send files. Check your Shizuku connection."; }
            String result = error;
            runOnUiThread(() -> {
                if (!alive() || current != p) return;
                if ("".equals(result)) {
                    success();
                } else if (allowAndroidFallback && result != null
                        && (result.contains("blocked by system security") || result.contains("USER_RESTRICTED"))) {
                    busy = false;
                    commitSystem(p, directUpdate(p));
                } else {
                    failed(result);
                }
            });
        }, "RerouteInstallerShizuku").start();
    }

    private void commitSystem(InstallerPackage p, boolean confirmedUpdate) {
        if (busy || current != p || p.blocked != null) return;
        if (!AppUpdateManager.canInstallPackages(this)) {
            message("Allow app installs from Reroute, then tap the button again.", COL_AMBER);
            AppUpdateManager.openUnknownSourcesSettings(this);
            return;
        }
        waitForWork(true, "Sending package to Android…", COL_MUTED);
        new Thread(() -> {
            PackageInstaller pi = getPackageManager().getPackageInstaller();
            try {
                PackageInstaller.SessionParams options = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                options.setSize(p.archive.bytes);
                options.setAppPackageName(p.info.packageName);
                options.setInstallReason(PackageManager.INSTALL_REASON_USER);
                if (Build.VERSION.SDK_INT >= 34) {
                    try { options.setRequestUpdateOwnership(true); } catch (Throwable ignored) {}
                }
                if (Build.VERSION.SDK_INT >= 31) options.setRequireUserAction(confirmedUpdate && directUpdate(p)
                        ? PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                        : PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
                session = pi.createSession(options);
                try (PackageInstaller.Session install = pi.openSession(session)) {
                    byte[] buf = new byte[131072];
                    int part = 0;
                    for (File file : p.archive.files) {
                        try (InputStream input = new FileInputStream(file);
                                OutputStream out = install.openWrite("part" + part++ + ".apk", 0, file.length())) {
                            for (int n; (n = input.read(buf)) != -1;) {
                                if (closed) throw new InterruptedIOException();
                                out.write(buf, 0, n);
                            }
                            install.fsync(out);
                        }
                    }
                    int id = session;
                    PendingIntent callback = PendingIntent.getBroadcast(this, id, new Intent(resultAction).setPackage(getPackageName()),
                            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
                    if (closed) throw new InterruptedIOException();
                    runOnUiThread(() -> {
                        if (alive() && session == id) message(confirmedUpdate ? "Installing update…"
                                : "Confirm installation in the Android dialog.", COL_MUTED);
                    });
                    install.commit(callback.getIntentSender());
                }
            } catch (Exception e) {
                abandon(session);
                runOnUiThread(() -> { if (alive()) failed("Android rejected the package. Check free storage and permissions."); });
            }
        }, "RerouteInstallerSession").start();
    }

    private void abandon(int id) {
        if (id < 0) return;
        try { getPackageManager().getPackageInstaller().abandonSession(id); }
        catch (RuntimeException ignored) {}
    }

    private void nativeFallback(InstallerPackage p) {
        if (busy || current != p || p.archive.files.length != 1) return;
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateFileProvider.getStagedUri(p.archive.dir), APK)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(view, PackageManager.MATCH_SYSTEM_ONLY)) {
            String name = r.activityInfo.packageName;
            if (!name.equals("com.android.packageinstaller") && !name.equals("com.google.android.packageinstaller")
                    && !name.equals("com.vivo.packageinstaller") && !name.equals("com.miui.global.packageinstaller")
                    && !name.equals("com.oplus.appdetail") && !name.equals("com.coloros.appdetail")
                    && !name.equals("com.bbk.appstore")) continue;
            if (open(view.setClassName(name, r.activityInfo.name))) { handedOff = true; return; }
        }
        message("System installer is unavailable.", COL_AMBER);
    }

    private void success() {
        session = -1;
        InstallerPackage p = current;
        consumedIncoming = true;
        setIntent(new Intent(Intent.ACTION_MAIN));
        if (p != null && p.info.packageName.equals(getPackageName())) {
            try { UpdateFileProvider.getUpdateFile(this).delete(); } catch (Throwable ignored) {}
        }
        waitForWork(false, "", COL_MUTED);
        content.removeAllViews();
        LinearLayout box = header();
        text(box, "INSTALLED", 12, MINT, true).setLetterSpacing(.08f);
        text(box, p != null ? p.name : "Application", 22, Color.WHITE, true);
        if (p != null) {
            text(box, p.info.packageName + "\nVersion " + p.version, 14, PALE, false);
            if (!p.info.packageName.equals(getPackageName())) {
                Intent launch = getPackageManager().getLaunchIntentForPackage(p.info.packageName);
                if (launch != null) {
                    TextView openBtn = primaryActionIn(box, "Open app", () -> open(launch));
                    openBtn.setGravity(Gravity.CENTER);
                }
            }
        }
        TextView doneBtn = actionIn(box, "Done", this::finish);
        doneBtn.setGravity(Gravity.CENTER);
        discard();
    }

    private void failed(String reason) {
        session = -1;
        waitForWork(false, reason, COL_CORAL);
        if (fallback != null) fallback.setVisibility(View.VISIBLE);
    }

    private void message(String value, int color) {
        status.setVisibility(value == null || value.isEmpty() ? View.GONE : View.VISIBLE);
        status.setText(value);
        status.setTextColor(color);
    }

    private void waitForWork(boolean on, String label, int color) {
        busy = on;
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        for (TextView button : new TextView[]{pick, quick, secondaryAction, system, fallback}) {
            if (button != null) { button.setEnabled(!on); button.setAlpha(on ? .5f : 1f); }
        }
        message(label, color);
    }

    private void discard() {
        permissionTarget = null;
        if (current != null && !handedOff) InstallerArchive.clear(current.archive.dir);
        handedOff = false;
        current = null;
        quick = secondaryAction = system = fallback = methodHint = null;
    }

    @Override protected void onDestroy() {
        closed = true;
        try { Shizuku.removeRequestPermissionResultListener(permissionListener); } catch (RuntimeException ignored) {}
        if (registered) unregisterReceiver(receiver);
        discard();
        super.onDestroy();
    }
}
