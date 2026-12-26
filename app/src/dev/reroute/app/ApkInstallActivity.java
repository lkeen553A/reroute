package dev.reroute.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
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
    private static final int MINT = 0xff34d399, PALE = 0xffcbd5e1;
    private LinearLayout content;
    private TextView status, pick, quick, system, fallback, methodHint;
    private ProgressBar progress;
    private InstallerPackage current, permissionTarget;
    private volatile boolean closed;
    private volatile int session = -1;
    private boolean busy, registered, handedOff;
    private int method;
    private static final String[] METHODS = {"Auto", "Shizuku", "Android"};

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
            InstallerPackage selected = permissionTarget;
            permissionTarget = null;
            if (selected == null || selected != current || !alive()) return;
            waitForWork(false, "", COL_MUTED);
            if (grant == PackageManager.PERMISSION_GRANTED) confirmQuick(selected);
            else message("Shizuku access was denied. You can still install via Android.", COL_AMBER);
        });
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        method = getSharedPreferences("reroute_installer", MODE_PRIVATE).getInt("method", 0);
        if (method < 0 || method >= METHODS.length) method = 0;
        page("Reroute Installer");
        body.getChildAt(0).setOnClickListener(v -> {
            if (isTaskRoot()) startActivity(new Intent(this, InfoActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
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
        receive(getIntent());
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

    private void empty() {
        content.removeAllViews();
        quick = system = fallback = null;
        LinearLayout box = header();
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.ic_reroute_installer);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(68), dp(68));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(12);
        box.addView(mark, lp);
        text(box, "Install apps", 20, Color.WHITE, true).setGravity(Gravity.CENTER);
        text(box, "APK   ·   XAPK   ·   APKS", 13, MINT, true).setGravity(Gravity.CENTER);
        TextView intro = text(box, "Inspect version, size, and permissions before installing.", 14, PALE, false);
        intro.setPadding(0, dp(10), 0, dp(12));
        intro.setGravity(Gravity.CENTER);
        TextView choose = primaryActionIn(box, "Choose file", this::openPicker);
        choose.setGravity(Gravity.CENTER);
        pick.setVisibility(View.GONE);
        LinearLayout help = cardIn(content);
        text(help, "From Messengers & Files", 16, Color.WHITE, true);
        text(help, "Tap \"Share\" on an APK/XAPK/APKS file and pick Reroute Installer. If it does not appear in the sheet, save the file and open it here.", 14, COL_MUTED, false);
        text(help, "How it works", 16, Color.WHITE, true).setPadding(0, dp(14), 0, dp(3));
        text(help, "In \"Auto\" mode, Reroute Installer chooses the best installation path for your device. First-time installs are confirmed by the system; eligible updates only need your confirmation here.", 14, COL_MUTED, false);
    }

    private void showPackage(InstallerPackage p) {
        current = p;
        content.removeAllViews();
        LinearLayout box = header();
        InstallerArchive a = p.archive;
        boolean update = p.installed != null;
        String kind = p.blocked != null ? "CANNOT INSTALL" : !update ? "INSTALL" : p.info.getLongVersionCode() == p.installed.getLongVersionCode()
                ? "REINSTALL" : "UPDATE";
        text(box, a.type + "   /   " + kind, 11, MINT, true).setLetterSpacing(.08f);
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
        TextView version = text(box, "Version   " + (update ? p.previous + "  →  " : "") + p.version, 14, Color.WHITE, true);
        version.setPadding(0, dp(12), 0, dp(4));
        String size = a.bytes < 1048576L ? Math.max(1, a.bytes / 1024) + " KB"
                : String.format(Locale.getDefault(), "%.1f MB", a.bytes / 1048576d);
        text(box, size + "   ·   APKs in bundle: " + a.files.length + "   ·   API " + p.info.applicationInfo.minSdkVersion + "+", 13, PALE, false);
        if (a.skipped > 0) text(box, "Skipped splits for other devices: " + a.skipped, 13, COL_MUTED, false);
        if (p.blocked == null) text(box, update ? "Signature matches installed version"
                : a.files.length > 1 ? "All split signatures verified" : "APK signature verified", 13, MINT, false);
        String permissions = "Permissions   " + p.permissions.size() + (p.added == 0 ? "" : "   ·   new " + p.added);
        if (p.permissions.isEmpty()) text(box, "No permissions requested", 14, PALE, false);
        else actionIn(box, permissions + "    ›", () -> showPermissions(p));
        if (p.blocked == null) {
            LinearLayout actions = cardIn(content);
            quick = primaryActionIn(actions, !update ? "Install" :
                    p.info.getLongVersionCode() == p.installed.getLongVersionCode() ? "Reinstall" : "Update",
                    () -> installSelected(p));
            system = actionIn(actions, methodTitle(), () -> showDarkPicker("Install method",
                    Arrays.asList("Auto · best for device", "Shizuku only", "Android system dialog"), index -> {
                        if (busy || current != p || index < 0 || index >= METHODS.length) return;
                        method = index;
                        getSharedPreferences("reroute_installer", MODE_PRIVATE).edit().putInt("method", index).apply();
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
        if (directUpdate(p)) {
            methodHint.setText("Confirm this update inside Reroute Installer. The phone may still ask for additional confirmation.");
        } else if (method == 1) {
            methodHint.setText("On some phones, a system prompt may still appear even with Shizuku.");
        } else if (method == 2 || RomProfile.isOriginOs(this)) {
            methodHint.setText("Confirm the installation in Android's system dialog. Make sure you trust the source.");
        } else {
            methodHint.setText("Uses Shizuku when available; otherwise opens Android's system dialog.");
        }
    }

    private void installSelected(InstallerPackage p) {
        if (busy || !hasWindowFocus() || current != p || p.blocked != null) return;
        if (directUpdate(p)) {
            String details = p.name + "\n" + p.info.packageName + "\n" + p.previous + "  →  " + p.version
                    + (p.added == 0 ? "" : "\nNew permissions: " + p.added)
                    + "\n\nAfter confirming, the update may install without an extra Android dialog.";
            createDarkDialog("Confirm update?", details, null, "Update", () -> {
                if (alive() && current == p && !busy) commitSystem(p, true);
            }, "Cancel").show();
        } else if (method == 2 || (method == 0 && RomProfile.isOriginOs(this))) {
            // OriginOS also confirms shell installs. Use one system dialog and retain installer attribution.
            commitSystem(p, false);
        } else prepareQuick(p);
    }

    private void showPermissions(InstallerPackage p) {
        TextView list = makeLabel(android.text.TextUtils.join("\n\n", p.permissions), 14, PALE);
        list.setTextIsSelectable(true);
        createDarkDialog("Requested permissions", p.added > 0 ? "New permissions are marked with \"+\"." : null,
                list, null, null, "Close").show();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!busy && permissionTarget == null) { setIntent(i); receive(i); }
    }

    private void receive(Intent i) {
        if (i == null || busy || Intent.ACTION_MAIN.equals(i.getAction())) return;
        try {
            Uri uri = Intent.ACTION_SEND.equals(i.getAction()) ? i.getParcelableExtra(Intent.EXTRA_STREAM) : i.getData();
            if (uri == null) uri = i.getData();
            ClipData clip = i.getClipData();
            if (uri == null && clip != null && clip.getItemCount() > 0) uri = clip.getItemAt(0).getUri();
            if (uri != null && "content".equals(uri.getScheme())) prepare(uri);
            else if (uri != null || i.getAction() != null) message("Save the file and select it from Reroute Installer.", COL_AMBER);
        } catch (RuntimeException badInput) { message("Could not read file link.", COL_CORAL); }
    }

    private void openPicker() {
        if (busy) return;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try { startActivityForResult(picker, PICK); }
        catch (RuntimeException unavailable) {
            try { startActivityForResult(picker.setAction(Intent.ACTION_GET_CONTENT), PICK); }
            catch (RuntimeException e) { toast("Could not open file picker."); }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent i) {
        super.onActivityResult(request, result, i);
        if (request == PICK && result == RESULT_OK && i != null && !busy) {
            setIntent(i);
            receive(i);
        }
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
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException("Failed to open file.");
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

    private void prepareQuick(InstallerPackage p) {
        if (busy || p != current) return;
        waitForWork(true, "Preparing installation…", COL_MUTED);
        new Thread(() -> {
            if (!ShizukuHelper.isBinderAlive()) ShizukuHelper.waitForBinderSync(getApplicationContext(), 1500L);
            ShizukuHelper.State state = ShizukuHelper.getState(getApplicationContext());
            runOnUiThread(() -> {
                if (!alive() || current != p) return;
                waitForWork(false, "", COL_MUTED);
                if (state == ShizukuHelper.State.READY) confirmQuick(p);
                else if (method == 0) commitSystem(p, false);
                else if (state == ShizukuHelper.State.NO_PERMISSION) {
                    permissionTarget = p;
                    message("Approve Reroute access in Shizuku.", COL_AMBER);
                    ShizukuHelper.requestPermission(ShizukuHelper.SHIZUKU_REQ_CODE);
                } else message("Start Shizuku or switch install method to \"Auto\".", COL_AMBER);
            });
        }, "RerouteInstallerCheckService").start();
    }

    private void confirmQuick(InstallerPackage p) {
        String details = p.name + "\n" + p.info.packageName + "\nVersion " + p.version
                + "\n\nReroute Installer uses Shizuku. The phone may still ask for confirmation. Continue only if you trust the source.";
        createDarkDialog("Install app?", details, null, "Install", () -> {
            if (!alive() || current != p || busy) return;
            waitForWork(true, "Installing via Shizuku… If a confirmation appears, verify the app name.", COL_MUTED);
            new Thread(() -> {
                String error;
                try { error = ShizukuHelper.installConfirmedApks(getApplicationContext(), p.archive.files); }
                catch (Exception e) { error = "Could not send files. Check your Shizuku connection."; }
                String result = error;
                runOnUiThread(() -> {
                    if (!alive() || current != p) return;
                    if ("".equals(result)) success(); else failed(result);
                });
            }, "RerouteInstallerShizuku").start();
        }, "Cancel").show();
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
                    && !name.equals("com.vivo.packageinstaller")) continue;
            if (open(view.setClassName(name, r.activityInfo.name))) { handedOff = true; return; }
        }
        message("System installer is unavailable.", COL_AMBER);
    }

    private void success() {
        session = -1;
        InstallerPackage p = current;
        waitForWork(false, "", COL_MUTED);
        content.removeAllViews();
        LinearLayout box = header();
        text(box, "INSTALLED", 12, MINT, true);
        text(box, p.name, 22, Color.WHITE, true);
        text(box, p.info.packageName + "\nVersion " + p.version, 14, PALE, false);
        if (!p.info.packageName.equals(getPackageName())) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(p.info.packageName);
            if (launch != null) primaryActionIn(box, "Open an app", () -> open(launch)).setGravity(Gravity.CENTER);
        }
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
        for (TextView button : new TextView[]{pick, quick, system, fallback}) {
            if (button != null) { button.setEnabled(!on); button.setAlpha(on ? .5f : 1f); }
        }
        message(label, color);
    }

    private void discard() {
        permissionTarget = null;
        if (current != null && !handedOff) InstallerArchive.clear(current.archive.dir);
        handedOff = false;
        current = null;
        quick = system = fallback = methodHint = null;
    }

    @Override protected void onDestroy() {
        closed = true;
        try { Shizuku.removeRequestPermissionResultListener(permissionListener); } catch (RuntimeException ignored) {}
        if (registered) unregisterReceiver(receiver);
        discard();
        super.onDestroy();
    }
}
