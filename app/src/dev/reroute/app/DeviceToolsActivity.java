package dev.reroute.app;

import android.Manifest;
import android.app.Dialog;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.media.*;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.NoiseSuppressor;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class DeviceToolsActivity extends ToolPage {
    public static final String PREF_MIC_GAIN_DB = "pref_mic_gain_db";
    public static final String PREF_MIC_NOISE_SUPPRESS = "pref_mic_noise_suppressor";
    private static final int REQ_MIC_TEST = 41;

    private final TextView[] slots = new TextView[3];
    private volatile boolean micTesting;
    private Thread micTestThread;
    private Dialog activeMicDialog;
    private TextView micTestBtn, micMeterLabel;
    private ProgressBar micMeterBar;

    static SharedPreferences micPrefs(Context ctx) {
        return ctx.getSharedPreferences(GeminiPowerService.PREFS_NAME, Context.MODE_PRIVATE);
    }

    static String formatGainDb(int gainDb) {
        return (gainDb > 0 ? "+" : "") + gainDb + " dB";
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        page("Device Tools");

        action("Reroute Installer  ·  APK, XAPK, APKS", () -> startActivity(new Intent(this, ApkInstallActivity.class)));
        note("Open a package here or choose Share → Reroute Installer from Files or any other app.");

        section("Vivo Super Pocket");
        note("Assign custom apps to Vivo Super Pocket shortcut cards. Unassigned slots stay stock.");
        for (int i = 0; i < slots.length; i++) {
            int index = i;
            slots[i] = action("", () -> choose(index));
        }
        Switch lockCards = new Switch(this);
        lockCards.setText("Show cards on lock screen");
        lockCards.setTextColor(Color.WHITE);
        lockCards.setTextSize(16);
        lockCards.setTypeface(AppTypography.medium(this));
        lockCards.setMinHeight(dp(54));
        lockCards.setSwitchPadding(dp(12));
        lockCards.setChecked(PocketShortcuts.prefs(this).getBoolean(PocketShortcuts.LOCK_CARDS, false));
        lockCards.setOnCheckedChangeListener((v, on) ->
                PocketShortcuts.prefs(this).edit().putBoolean(PocketShortcuts.LOCK_CARDS, on).apply());
        body.addView(lockCards, new LinearLayout.LayoutParams(-1, -2));
        note("Displays custom card names and icons in Super Pocket. Unlock the phone to open an assigned app.");
        action("Super Pocket settings", () -> {
            if (!open(new Intent("com.vivo.card.action.OPEN_CARD_SETTINGS").setPackage("com.vivo.card"))) {
                toast("Super Pocket settings were not found on this ROM");
            }
        });

        section("Microphone & Audio");
        action("Multi-Audio (Simultaneous Sound)", () -> startActivity(new Intent(this, MultiAudioActivity.class)));
        note("Play audio from multiple apps simultaneously (music + camera, Telegram, games, or navigation without pausing) via Shizuku or ADB.");
        action("Microphone & Audio menu", this::showMicMenu);
        note("Live microphone level test, gain (-12 to +18 dB), hardware noise suppression, and quick audio settings.");
        if (!BuildFlavor.IS_LITE) {
            action("Voice Recorder (Offline WAV)", () -> full("AudioNotesActivity"));
            note("Record 16 kHz uncompressed voice notes offline using your Reroute gain and noise suppression.");
        }

        section("Offline Photo Tools");
        if (!BuildFlavor.IS_LITE) {
            action("Upscale Photo Detail  ·  ×3", () -> full("PhotoDetailActivity"));
            action("Offline AI Eraser Studio", () -> full("AiEraserActivity"));
            note("Runs locally on your device via ONNX Runtime. Photos never leave your phone.");
        }
        action("Vivo Gallery Offline Models", () -> VivoNativeAiHelper.openVivoOfflineModelsScreen(this));
        note("Stock Vivo cloud photo features depend on regional server availability.");
    }

    private void full(String name) {
        if (!open(new Intent().setClassName(this, getPackageName() + "." + name))) {
            toast("Feature unavailable in this build");
        }
    }

    private void showMicMenu() {
        stopMicTest();
        SharedPreferences sp = micPrefs(this);
        int curGain = sp.getInt(PREF_MIC_GAIN_DB, 0);
        boolean nsAvail = NoiseSuppressor.isAvailable();
        boolean curNs = nsAvail && sp.getBoolean(PREF_MIC_NOISE_SUPPRESS, true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout meterCard = cardIn(content);
        TextView meterTitle = makeLabel("Live Microphone Test", 14, Color.WHITE);
        meterTitle.setTypeface(AppTypography.bold(this));
        meterTitle.setPadding(0, 0, 0, dp(4));
        meterCard.addView(meterTitle, new LinearLayout.LayoutParams(-1, -2));

        micMeterBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        micMeterBar.setMax(100);
        micMeterBar.setProgress(0);
        micMeterBar.setProgressTintList(ColorStateList.valueOf(COL_ACCENT));
        micMeterBar.setProgressBackgroundTintList(ColorStateList.valueOf(0xff1d2d29));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, dp(10));
        barLp.topMargin = dp(4);
        barLp.bottomMargin = dp(6);
        meterCard.addView(micMeterBar, barLp);

        micMeterLabel = makeLabel("Tap the button below and speak a few words", 13, COL_MUTED);
        micMeterLabel.setPadding(0, 0, 0, dp(6));
        meterCard.addView(micMeterLabel, new LinearLayout.LayoutParams(-1, -2));

        micTestBtn = actionIn(meterCard, "Test microphone", this::toggleMicTest);
        micTestBtn.setGravity(Gravity.CENTER);

        LinearLayout tuneCard = cardIn(content);
        TextView gainLabel = makeLabel("Reroute microphone gain: " + formatGainDb(curGain), 14, Color.WHITE);
        gainLabel.setTypeface(AppTypography.bold(this));
        gainLabel.setPadding(0, 0, 0, dp(2));
        tuneCard.addView(gainLabel, new LinearLayout.LayoutParams(-1, -2));

        SeekBar slider = new SeekBar(this);
        slider.setMax(30);
        slider.setProgress(Math.max(0, Math.min(30, curGain + 12)));
        slider.setThumbTintList(ColorStateList.valueOf(COL_ACCENT));
        slider.setProgressTintList(ColorStateList.valueOf(COL_ACCENT));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(0xff1f342f));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
            public void onProgressChanged(SeekBar s, int progress, boolean touch) {
                int db = progress - 12;
                gainLabel.setText("Reroute microphone gain: " + formatGainDb(db));
                sp.edit().putInt(PREF_MIC_GAIN_DB, db).apply();
            }
        });
        tuneCard.addView(slider, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout nsRow = new LinearLayout(this);
        nsRow.setOrientation(LinearLayout.HORIZONTAL);
        nsRow.setGravity(Gravity.CENTER_VERTICAL);
        nsRow.setPadding(0, dp(8), 0, 0);
        TextView nsTxt = makeLabel(nsAvail ? "Hardware Noise Suppression" : "Noise suppression unsupported", 14,
                nsAvail ? Color.WHITE : COL_MUTED);
        nsTxt.setPadding(0, 0, dp(8), 0);
        nsRow.addView(nsTxt, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch nsSwitch = new Switch(this);
        nsSwitch.setEnabled(nsAvail);
        nsSwitch.setChecked(curNs);
        nsSwitch.setThumbTintList(ColorStateList.valueOf(curNs ? COL_ACCENT : 0xff7b8e94));
        nsSwitch.setTrackTintList(ColorStateList.valueOf(curNs ? 0x6634d399 : 0xff223036));
        nsSwitch.setOnCheckedChangeListener((v, on) -> {
            sp.edit().putBoolean(PREF_MIC_NOISE_SUPPRESS, on).apply();
            nsSwitch.setThumbTintList(ColorStateList.valueOf(on ? COL_ACCENT : 0xff7b8e94));
            nsSwitch.setTrackTintList(ColorStateList.valueOf(on ? 0x6634d399 : 0xff223036));
        });
        nsRow.addView(nsSwitch, new LinearLayout.LayoutParams(-2, -2));
        tuneCard.addView(nsRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout linksCard = cardIn(content);
        TextView linksTitle = makeLabel("System Audio & Recorder Shortcuts", 14, COL_ACCENT);
        linksTitle.setTypeface(AppTypography.bold(this));
        linksTitle.setPadding(0, 0, 0, dp(4));
        linksCard.addView(linksTitle, new LinearLayout.LayoutParams(-1, -2));

        actionIn(linksCard, "Voice Isolation / AudioFX", this::openVivoMicOrAudioFx);
        actionIn(linksCard, "Android Sound Settings", () -> open(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        actionIn(linksCard, "Open System Recorder", this::openSystemRecorder);
        if (!BuildFlavor.IS_LITE) {
            actionIn(linksCard, "Reroute Voice Recorder", () -> {
                if (activeMicDialog != null) activeMicDialog.dismiss();
                full("AudioNotesActivity");
            });
        }

        activeMicDialog = createDarkDialog("Microphone & Audio",
                "Gain and noise suppression apply to the live mic test and Reroute recordings. Call voice isolation is controlled by the system AudioFX panel.",
                content, null, null, "Close");
        activeMicDialog.setOnDismissListener(d -> stopMicTest());
        activeMicDialog.show();
    }

    private void openVivoMicOrAudioFx() {
        if (open(new Intent("bbk.media.action.DISPLAY_MIC_MODE_CONTROL_PANEL").setPackage("com.vivo.audiofx"))) return;
        Intent audioFxLaunch = getPackageManager().getLaunchIntentForPackage("com.vivo.audiofx");
        if (audioFxLaunch != null && open(audioFxLaunch)) return;
        Intent effectPanel = new Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
        effectPanel.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, getPackageName());
        effectPanel.putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_VOICE);
        if (open(effectPanel)) return;
        if (open(new Intent(Settings.ACTION_SOUND_SETTINGS))) {
            toast("Open Sound & Vibration → Voice Isolation (or toggle it in Quick Settings during a call)");
        }
    }

    private void openSystemRecorder() {
        for (String pkg : new String[]{"com.android.bbksoundrecorder", "com.vivo.soundrecorder", "com.coloros.soundrecorder"}) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null && open(launch)) return;
        }
        if (!open(new Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION))) {
            toast("System voice recorder was not found");
        }
    }

    private void toggleMicTest() {
        if (micTesting) {
            stopMicTest();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC_TEST);
            return;
        }
        AudioManager am = getSystemService(AudioManager.class);
        if (am != null && am.getMode() != AudioManager.MODE_NORMAL) {
            toast("Mic test is unavailable during an active call");
            return;
        }
        micTesting = true;
        if (micTestBtn != null) micTestBtn.setText("Stop test");
        if (micMeterLabel != null) {
            micMeterLabel.setTextColor(COL_ACCENT);
            micMeterLabel.setText("Listening to microphone…");
        }
        pauseWakeWordIfPresent(true);
        micTestThread = new Thread(this::runMicTestLoop, "RerouteMicTest");
        micTestThread.start();
    }

    private void stopMicTest() {
        micTesting = false;
        Thread t = micTestThread;
        micTestThread = null;
        if (t != null) t.interrupt();
        runOnUiThread(() -> {
            if (micTestBtn != null) micTestBtn.setText("Test microphone");
            if (micMeterBar != null) micMeterBar.setProgress(0);
            if (micMeterLabel != null) {
                micMeterLabel.setTextColor(COL_MUTED);
                micMeterLabel.setText("Test stopped");
            }
        });
    }

    private void runMicTestLoop() {
        AudioRecord rec = null;
        NoiseSuppressor nsEffect = null;
        try {
            waitWakeWordStoppedIfPresent();
            if (!micTesting) return;
            int rate = 16000;
            int minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            rec = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(minBuf * 2, 4096));
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IllegalStateException("Microphone is busy in another app");
            }
            boolean wantNs = NoiseSuppressor.isAvailable()
                    && micPrefs(this).getBoolean(PREF_MIC_NOISE_SUPPRESS, true);
            if (NoiseSuppressor.isAvailable()) {
                nsEffect = NoiseSuppressor.create(rec.getAudioSessionId());
                if (nsEffect != null) nsEffect.setEnabled(wantNs);
            }
            short[] buf = new short[1600];
            rec.startRecording();
            while (micTesting && !Thread.currentThread().isInterrupted()) {
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) break;
                int gainDb = micPrefs(this).getInt(PREF_MIC_GAIN_DB, 0);
                double factor = Math.pow(10.0, gainDb / 20.0);
                int peak = 0;
                for (int i = 0; i < n; i++) {
                    int scaled = (int) Math.round(Math.abs(buf[i]) * factor);
                    if (scaled > peak) peak = scaled;
                }
                final int pct = Math.min(100, (peak * 100) / 32768);
                final boolean clip = peak >= 32760;
                final String state = clip ? "Clipping (lower gain)"
                        : (pct < 4 ? "Quiet" : (pct < 65 ? "Normal level" : "Loud"));
                final int color = clip ? COL_CORAL : (pct < 4 ? COL_MUTED : COL_GREEN);
                runOnUiThread(() -> {
                    if (!micTesting || !alive()) return;
                    if (micMeterBar != null) {
                        micMeterBar.setProgress(pct);
                        micMeterBar.setProgressTintList(ColorStateList.valueOf(clip ? COL_CORAL : COL_ACCENT));
                    }
                    if (micMeterLabel != null) {
                        micMeterLabel.setTextColor(color);
                        micMeterLabel.setText("Level: " + pct + "%  ·  " + state);
                    }
                });
            }
        } catch (Throwable e) {
            final String msg = e.getMessage() != null ? e.getMessage() : "Microphone unavailable";
            runOnUiThread(() -> {
                if (micMeterLabel != null) {
                    micMeterLabel.setTextColor(COL_CORAL);
                    micMeterLabel.setText("Error: " + msg);
                }
            });
        } finally {
            if (nsEffect != null) try { nsEffect.release(); } catch (Throwable ignored) {}
            if (rec != null) try { rec.stop(); } catch (Throwable ignored) {}
            if (rec != null) try { rec.release(); } catch (Throwable ignored) {}
            pauseWakeWordIfPresent(false);
            micTesting = false;
            runOnUiThread(() -> {
                if (micTestBtn != null) micTestBtn.setText("Test microphone");
            });
        }
    }

    private void pauseWakeWordIfPresent(boolean paused) {
        if (BuildFlavor.IS_LITE) return;
        try {
            Class<?> cls = Class.forName(getPackageName() + ".WakeWordService");
            cls.getMethod("setEnrollmentPaused", Context.class, boolean.class)
                    .invoke(null, getApplicationContext(), paused);
        } catch (Throwable ignored) {}
    }

    private void waitWakeWordStoppedIfPresent() {
        if (BuildFlavor.IS_LITE) return;
        try {
            Class<?> cls = Class.forName(getPackageName() + ".WakeWordService");
            cls.getMethod("waitForCaptureStopped", long.class).invoke(null, 600L);
        } catch (Throwable ignored) {}
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC_TEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                toggleMicTest();
            } else {
                toast("Microphone permission is required for the test");
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        updateSlots();
    }

    @Override protected void onPause() {
        stopMicTest();
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopMicTest();
        super.onDestroy();
    }

    private void updateSlots() {
        for (int i = 0; i < slots.length; i++) {
            String pkg = PocketShortcuts.prefs(this).getString(PocketShortcuts.KEYS[i], "");
            String name = "Stock";
            if (!pkg.isEmpty()) {
                try {
                    name = getPackageManager().getApplicationLabel(
                            getPackageManager().getApplicationInfo(pkg, 0)).toString();
                } catch (Exception e) {
                    name = "Not installed";
                }
            }
            slots[i].setText(PocketShortcuts.NAMES[i] + "   ·   " + name);
        }
    }

    private void choose(int index) {
        TextView view = slots[index];
        view.setEnabled(false);
        view.setText("Loading apps…");
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<String> packages = new ArrayList<>(), labels = new ArrayList<>();
            packages.add("");
            labels.add("Keep stock card");
            List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER), 0);
            apps.sort(new ResolveInfo.DisplayNameComparator(pm));
            for (ResolveInfo app : apps) {
                String pkg = app.activityInfo.packageName;
                if (packages.contains(pkg) || !app.activityInfo.exported) continue;
                packages.add(pkg);
                labels.add(app.loadLabel(pm).toString());
            }
            runOnUiThread(() -> {
                if (!alive()) return;
                view.setEnabled(true);
                updateSlots();
                showDarkPicker(PocketShortcuts.NAMES[index], labels, i -> {
                    String pkg = packages.get(i);
                    PocketShortcuts.prefs(this).edit().putString(PocketShortcuts.KEYS[index], pkg).apply();
                    updateSlots();
                });
            });
        }, "PocketApps").start();
    }
}
