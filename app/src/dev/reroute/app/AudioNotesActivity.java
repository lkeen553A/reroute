package dev.reroute.app;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.audiofx.NoiseSuppressor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.util.concurrent.*;

/** On-device Voice Recorder with live gain (-12 to +18 dB) and hardware noise suppression. */
public final class AudioNotesActivity extends ToolPage {
    private static final int RATE = 16000;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView status, record, share;
    private CheckBox noise;
    private Uri source;
    private volatile int gain;
    private volatile boolean recording;
    private boolean busy;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        page("Voice Recorder");
        Intent i = getIntent();
        source = Intent.ACTION_SEND.equals(i.getAction()) ? i.getParcelableExtra(Intent.EXTRA_STREAM) : i.getData();
        if (source != null && !"content".equals(source.getScheme())) source = null;

        note("Record uncompressed 16 kHz WAV voice notes completely offline. Settings stay synced with the Microphone & Audio menu. Leaving this screen saves the recording to Music/Reroute.");
        status = note(source == null ? "Ready to record" : "Audio file attached");

        SharedPreferences shared = DeviceToolsActivity.micPrefs(this);
        SharedPreferences legacy = getPreferences(MODE_PRIVATE);
        int initGain = shared.contains(DeviceToolsActivity.PREF_MIC_GAIN_DB)
                ? shared.getInt(DeviceToolsActivity.PREF_MIC_GAIN_DB, 0)
                : legacy.getInt("gain", 0);
        boolean initNs = shared.contains(DeviceToolsActivity.PREF_MIC_NOISE_SUPPRESS)
                ? shared.getBoolean(DeviceToolsActivity.PREF_MIC_NOISE_SUPPRESS, true)
                : legacy.getBoolean("ns", true);

        LinearLayout micCard = card();
        TextView gainText = makeLabel("", 14, android.graphics.Color.WHITE);
        gainText.setTypeface(AppTypography.bold(this));
        micCard.addView(gainText, new LinearLayout.LayoutParams(-1, -2));

        SeekBar slider = new SeekBar(this);
        slider.setMax(30);
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(COL_ACCENT));
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(COL_ACCENT));
        slider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff203632));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                shared.edit().putInt(DeviceToolsActivity.PREF_MIC_GAIN_DB, gain).apply();
            }
            public void onProgressChanged(SeekBar s, int progress, boolean touch) {
                gain = progress - 12;
                gainText.setText("Gain   " + DeviceToolsActivity.formatGainDb(gain));
            }
        });
        slider.setProgress(Math.max(0, Math.min(30, initGain + 12)));
        gain = slider.getProgress() - 12;
        gainText.setText("Gain   " + DeviceToolsActivity.formatGainDb(gain));
        micCard.addView(slider, new LinearLayout.LayoutParams(-1, -2));

        noise = new CheckBox(this);
        boolean supported = NoiseSuppressor.isAvailable();
        noise.setText(supported ? "Hardware noise suppression" : "Noise suppression unavailable");
        noise.setTextColor(supported ? android.graphics.Color.WHITE : COL_MUTED);
        noise.setButtonTintList(android.content.res.ColorStateList.valueOf(COL_ACCENT));
        noise.setEnabled(supported);
        noise.setChecked(supported && initNs);
        noise.setOnCheckedChangeListener((v, on) -> shared.edit().putBoolean(DeviceToolsActivity.PREF_MIC_NOISE_SUPPRESS, on).apply());
        micCard.addView(noise, new LinearLayout.LayoutParams(-1, -2));

        record = action("Record voice", this::toggle);
        share = action("Share recording", () -> {
            if (source == null) return;
            Intent send = new Intent(Intent.ACTION_SEND).setType("audio/wav")
                    .putExtra(Intent.EXTRA_STREAM, source).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("Recording", source));
            open(Intent.createChooser(send, "Share recording"));
        });
        share.setVisibility(source != null ? View.VISIBLE : View.GONE);
        update();
    }

    private void update() {
        record.setEnabled(!busy || recording);
        record.setText(recording ? "Stop and save" : "Record voice");
        noise.setEnabled(!busy && NoiseSuppressor.isAvailable());
    }

    private void toggle() {
        if (recording) {
            recording = false;
            record.setEnabled(false);
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        if (getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) {
            toast("Recording is unavailable during an active call");
            return;
        }
        boolean ns = noise.isChecked();
        busy = recording = true;
        share.setVisibility(View.GONE);
        update();
        WakeWordService.setEnrollmentPaused(this, true);
        worker.execute(() -> capture(ns));
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code == 2 && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) toggle();
        else toast("Microphone permission is required to record");
    }

    private void capture(boolean suppress) {
        AudioRecord mic = null;
        NoiseSuppressor effect = null;
        File tmp = null;
        try {
            WakeWordService.waitForCaptureStopped(700);
            if (!recording) throw new IOException("Recording canceled");
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            mic = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, 8192));
            if (NoiseSuppressor.isAvailable()) effect = NoiseSuppressor.create(mic.getAudioSessionId());
            if (effect != null) effect.setEnabled(suppress);
            if (suppress && (effect == null || !effect.getEnabled())) {
                runOnUiThread(() -> toast("Device did not enable noise suppression"));
            }
            tmp = File.createTempFile("voice-", ".wav", getCacheDir());
            try (RandomAccessFile wav = new RandomAccessFile(tmp, "rw")) {
                wav.seek(44);
                short[] samples = new short[1600];
                ByteBuffer data = ByteBuffer.allocate(samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
                int bytes = 0;
                mic.startRecording();
                while (recording && bytes < RATE * 2 * 3600) {
                    int n = mic.read(samples, 0, samples.length);
                    if (n <= 0) throw new IOException("Microphone unavailable");
                    double factor = Math.pow(10, gain / 20.0);
                    data.clear();
                    int peak = 0;
                    for (int k = 0; k < n; k++) {
                        int value = (int) Math.round(samples[k] * factor);
                        peak = Math.max(peak, Math.abs(value));
                        data.putShort((short) Math.max(-32768, Math.min(32767, value)));
                    }
                    wav.write(data.array(), 0, n * 2);
                    bytes += n * 2;
                    String info = "Recording · " + bytes / (2 * RATE) + " s   ·   "
                            + (peak >= 32767 ? "Clipping" : "Peak " + peak * 100 / 32768 + "%");
                    runOnUiThread(() -> record.setText(info + "\nStop and save"));
                }
                mic.stop();
                if (bytes == 0) throw new IOException("No audio captured");
                wav.seek(0);
                wav.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                        .putInt(0x46464952).putInt(bytes + 36).putInt(0x45564157).putInt(0x20746d66)
                        .putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2)
                        .putShort((short) 2).putShort((short) 16).putInt(0x61746164).putInt(bytes).array());
            }
            Uri saved = save(tmp);
            runOnUiThread(() -> {
                source = saved;
                status.setText("Recording saved to Music/Reroute");
                share.setVisibility(View.VISIBLE);
            });
        } catch (Exception e) {
            runOnUiThread(() -> toast("Recording failed: " + e.getMessage()));
        } finally {
            if (effect != null) effect.release();
            if (mic != null) mic.release();
            if (tmp != null) tmp.delete();
            WakeWordService.setEnrollmentPaused(getApplicationContext(), false);
            runOnUiThread(() -> { recording = busy = false; if (alive()) update(); });
        }
    }

    private Uri save(File tmp) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Audio.Media.DISPLAY_NAME, "Reroute-" + System.currentTimeMillis() + ".wav");
        v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav");
        v.put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Reroute");
        v.put(MediaStore.Audio.Media.IS_PENDING, 1);
        ContentResolver cr = getContentResolver();
        Uri uri = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("Storage unavailable");
        try {
            try (InputStream in = new FileInputStream(tmp); OutputStream out = cr.openOutputStream(uri)) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) != -1; ) out.write(buf, 0, n);
            }
            v.clear();
            v.put(MediaStore.Audio.Media.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            return uri;
        } catch (Exception e) {
            cr.delete(uri, null, null);
            throw e;
        }
    }

    @Override protected void onStop() {
        if (recording) { recording = false; record.setEnabled(false); }
        super.onStop();
    }
    @Override protected void onDestroy() {
        recording = false;
        worker.shutdown();
        super.onDestroy();
    }
}
