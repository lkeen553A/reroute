package dev.reroute.app;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.function.BooleanSupplier;

/** Main-thread, gesture-scoped handoff to the user's chosen app. No persistent or remote results. */
final class AppVoiceInput {
    private final GeminiPowerService service;
    private final Handler handler;
    private final BooleanSupplier recording;
    private final AppMicPolicy policy = new AppMicPolicy();
    private final Runnable poll = this::check;
    private ComponentName target;
    private int attempts;
    private String result = "";
    private String route = "idle";
    private boolean confirmed;
    private static final java.util.concurrent.ExecutorService ASSIST =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final String ROLE_HINT = "Set Google as your default digital assistant in Android.";
    private volatile long requestId;
    private boolean panel;
    private String liveSource;
    private boolean livePressed;
    private long panelSentAt;
    private int panelWaitMs;
    private int panelWindow = -1;

    AppVoiceInput(GeminiPowerService service, Handler handler, BooleanSupplier recording) {
        this.service = service;
        this.handler = handler;
        this.recording = recording;
    }

    boolean pending() { return policy.pending(); }
    String result() { return result; }
    boolean confirmed() { return confirmed; }
    boolean lastWasLive() { return "gemini_live".equals(route) || "gemini_live_panel".equals(route); }

    String diagnostic() {
        return "route=" + route + ", " + (result.isEmpty() ? "no trigger after service start" : result);
    }

    void startPanel(ComponentName name) {
        cancel();
        liveSource = null;
        panel = true;
        route = "google_panel";
        panelWindow = -1;
        panelSentAt = 0L;
        panelWaitMs = AssistantTiming.read(service, service.getActiveProfile()).microphone(true);
        attempts = 0;
        confirmed = false;
        target = name;
        long now = SystemClock.elapsedRealtime();
        policy.begin(name == null ? AppMicPolicy.BARD : name.getPackageName(), now);
        if (!enabled() || service.isPackageExcluded(AppMicPolicy.GOOGLE)) { cancel(); return; }
        if (!GoogleAssistPanel.selected(service)) { missingRole(); return; }
        WakeWordService.pauseForAssistant();
        result = "Requesting the Google assistant panel";
        final long id = ++requestId;
        ASSIST.execute(() -> {
            int outcome;
            try {
                outcome = ShizukuHelper.requestGoogleAssist(service, () ->
                        GoogleAssistPanel.fresh(id, requestId, SystemClock.elapsedRealtime() - now)
                        && service == GeminiPowerService.instance && service.isMasterEnabled()
                        && matchesHold(name) && PowerUnlockActivity.ready(service)
                        && !service.isForegroundAppBlacklisted() && !AutoStartAutomationEngine.isActive()
                        && !BlueLmPowerWakeupEngine.isActive());
            } catch (RuntimeException error) { outcome = GoogleAssistPanel.UNCERTAIN; }
            final int status = outcome;
            handler.post(() -> afterKey(id, now, status));
        });
    }

    private void missingRole() {
        finish(ROLE_HINT);
        android.widget.Toast.makeText(service, L10n.tr(ROLE_HINT), android.widget.Toast.LENGTH_LONG).show();
    }

    private void afterKey(long id, long startedAt, int status) {
        if (id != requestId || !pending()) return;
        if (!enabled()) { cancel(); return; }
        if (status == GoogleAssistPanel.ROLE_CHANGED || !GoogleAssistPanel.selected(service)) {
            missingRole();
            return;
        }
        if (status == GoogleAssistPanel.CANCELLED) {
            finish("Request canceled. Check your Shizuku connection and hold power again.");
            return;
        }
        route = status == GoogleAssistPanel.UNAVAILABLE ? "vis_assist_button"
                : status == GoogleAssistPanel.UNCERTAIN ? "assist_key_unknown" : "assist_key";
        if (status == GoogleAssistPanel.UNAVAILABLE) {
            // Voice session only. Never fall through to search or the launcher.
            if (!GoogleAssistPanel.fresh(id, requestId, SystemClock.elapsedRealtime() - startedAt)
                    || !VoiceAssistInvoker.invokeGeminiOverlay(service, false,
                    VoiceAssistInvoker.INVOCATION_TYPE_ASSIST_BUTTON, VoiceAssistInvoker.SHOW_SOURCE_ASSIST_GESTURE)) {
                finish("Could not open the Google panel. Check your Shizuku connection.");
                return;
            }
        }
        // A successful key dispatch is not confirmation of a visible or listening assistant.
        // On transport uncertainty, observe only. Do not send a second toggle.
        panelSentAt = SystemClock.elapsedRealtime();
        result = "Waiting for the Google voice panel";
        handler.post(poll);
    }

    void start(ComponentName name) {
        cancel();
        liveSource = null;
        panel = false;
        route = "app_mic";
        confirmed = false;
        if (name == null) { finish("Could not open the selected app"); return; }
        target = name;
        attempts = 0;
        WakeWordService.pauseForAssistant();
        result = "Waiting for the microphone button";
        policy.begin(name.getPackageName(), SystemClock.elapsedRealtime());
        handler.postDelayed(poll, 180L);
    }

    void startLive(String source) {
        cancel();
        panel = GoogleAssistPanel.selected(service);
        confirmed = false;
        livePressed = false;
        attempts = 0;
        liveSource = source;
        route = panel ? "gemini_live_panel" : "gemini_live";
        try {
            if (panel) {
                target = null;
                panelWindow = -1;
                if (!enabled()) { finish("Gemini Live launch cancelled"); return; }
                WakeWordService.pauseForAssistant();
                policy.begin(AppMicPolicy.GOOGLE, SystemClock.elapsedRealtime());
                result = "Waiting for the Gemini Live button";
                // Request just the Google overlay. Do not send an assist screenshot,
                // start regular dictation, or toggle a second time after dispatch.
                if (!VoiceAssistInvoker.invokeGeminiOverlay(service, false,
                        VoiceAssistInvoker.DEFAULT_INVOCATION_TYPE, VoiceAssistInvoker.SHOW_SOURCE_ASSIST_GESTURE)) {
                    liveHint("Could not open the Gemini Live panel. Check that Google is your default assistant.");
                    return;
                }
                handler.postDelayed(poll, 120L);
                return;
            }
            // Without a Google voice service, retain the app launch for users
            // who have selected a different system assistant.
            Intent launch = service.getPackageManager().getLaunchIntentForPackage(AppMicPolicy.BARD);
            target = launch == null ? null : launch.getComponent();
            if (target == null || !AppMicPolicy.BARD.equals(target.getPackageName())) {
                liveHint("Install the official Gemini app to use Gemini Live.");
                return;
            }
            if (!enabled()) { finish("Gemini Live launch cancelled"); return; }
            WakeWordService.pauseForAssistant();
            policy.begin(AppMicPolicy.BARD, SystemClock.elapsedRealtime());
            result = "Waiting for the Gemini Live button";
            service.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            handler.postDelayed(poll, 180L);
        } catch (RuntimeException unavailable) {
            liveHint("Could not open the Gemini app.");
        }
    }

    private void liveHint(String message) {
        finish(message);
        android.widget.Toast.makeText(service, L10n.tr(message), android.widget.Toast.LENGTH_SHORT).show();
    }

    void observe(String pkg, CharSequence cls, int id) {
        if (!pending()) return;
        if (!panel && liveSource != null && policy.waitForLiveLaunch(pkg, SystemClock.elapsedRealtime())) return;
        // A state event may describe the keyboard, system decorations or the
        // outgoing launcher. Only the active root establishes panel ownership.
        // Permission dialogs, Live and a real foreground change still cancel.
        if (panel && !policy.target(pkg) && !AppMicPolicy.permissionWindow(pkg)) {
            if (panelWindow == -1 || panelStillFocused()) return;
        }
        policy.observe(pkg, cls, id);
        if (!pending()) finish(liveSource != null ? "The window changed. Stopped looking for the Live button."
                : panel ? "Window changed. Panel request ended."
                : "Window changed. Microphone button left untouched");
    }

    private boolean panelStillFocused() {
        AccessibilityNodeInfo current = null;
        try {
            current = service.getRootInActiveWindow();
            return current != null && panelWindow == current.getWindowId()
                    && AppMicPolicy.GOOGLE.equals(String.valueOf(current.getPackageName()));
        } catch (RuntimeException unavailable) {
            return false;
        } finally {
            if (current != null) current.recycle();
        }
    }

    void cancel() {
        if (pending()) finish(liveSource != null ? "Gemini Live launch cancelled" : "Voice input launch canceled");
    }

    private void finish(String message) {
        requestId++;
        handler.removeCallbacks(poll);
        policy.cancel();
        target = null;
        liveSource = null;
        result = message;
    }

    // A direct system panel has no launcher target. Keep the saved action 17 from
    // earlier previews working, and cancel a pending request on a selection change.
    private boolean matchesHold(ComponentName name) {
        if (name == null) return service.getPowerHoldAction() == GeminiPowerService.ACTION_GOOGLE_PANEL;
        return service.getPowerHoldAction() == GeminiPowerService.ACTION_GEMINI_MIC
                && name.flattenToString().equals(GeminiPowerService.getPrefString(
                        service, GeminiPowerService.PREF_HOLD_APP, ""));
    }

    private boolean enabled() {
        return service == GeminiPowerService.instance && service.isMasterEnabled()
                && (panel || target != null)
                && (liveSource == null ? matchesHold(target)
                    : GeminiLive.selected(service, liveSource) && !service.isPackageExcluded(AppMicPolicy.GOOGLE))
                && !service.isForegroundAppBlacklisted()
                && !service.isPackageExcluded(target != null ? target.getPackageName()
                        : liveSource != null ? AppMicPolicy.GOOGLE : AppMicPolicy.BARD)
                && !AutoStartAutomationEngine.isActive() && !BlueLmPowerWakeupEngine.isActive()
                && PowerUnlockActivity.ready(service);
    }

    private boolean stillActive(String pkg, int id) {
        if (!enabled() || !policy.inTime(SystemClock.elapsedRealtime())) return false;
        AccessibilityNodeInfo current = service.getRootInActiveWindow();
        if (current == null) return false;
        try {
            return current.getWindowId() == id && current.getPackageName() != null
                    && pkg.contentEquals(current.getPackageName())
                    && (!panel || (panelWindow == id && hasFloatyControl(current)))
                    && (panel && liveSource != null ? !livePressed && GoogleAssistPanel.selected(service)
                        : !recording.getAsBoolean());
        } finally { current.recycle(); }
    }

    private static boolean hasFloatyControl(AccessibilityNodeInfo root) {
        String prefix = AppMicPolicy.GOOGLE + ":id/assistant_robin_floaty_single_line_";
        return visibleControl(root, prefix + "query", prefix + "voice_wave_view");
    }

    private static boolean visibleControl(AccessibilityNodeInfo root, String... ids) {
        for (String id : ids) {
            java.util.List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(id);
            if (nodes == null) continue;
            boolean visible = false;
            for (AccessibilityNodeInfo node : nodes) {
                if (node == null) continue;
                visible |= node.isVisibleToUser();
                node.recycle();
            }
            if (visible) return true;
        }
        return false;
    }

    private void checkLivePanel(AccessibilityNodeInfo root, String pkg, int id) {
        if (AppMicPolicy.panelLeft(panelWindow, pkg, id)) {
            finish("The window changed. Stopped looking for the Live button.");
            return;
        }
        if (!AppMicPolicy.GOOGLE.equals(pkg)) {
            handler.postDelayed(poll, 140L);
            return;
        }
        if (visibleControl(root, GeminiLive.PANEL_CONTENT, GeminiLive.PANEL_CONTROLS)) {
            confirmed = true;
            finish("The floating Gemini Live panel is open");
            return;
        }
        if (!livePressed && hasFloatyControl(root)) {
            panelWindow = id;
            AppMicButton.Result state = AppMicButton.tryLivePanel(root, () -> stillActive(pkg, id));
            if (state == AppMicButton.Result.ACCEPTED) {
                livePressed = true;
                result = "The Gemini Live button accepted the tap";
            } else if (state == AppMicButton.Result.CHANGED) {
                cancel();
                return;
            } else if (state != AppMicButton.Result.WAIT) {
                liveHint("Could not select the Gemini Live button. Open Live manually.");
                return;
            }
        }
        handler.postDelayed(poll, ++attempts < 9 ? 120L : 280L);
    }

    private void check() {
        if (!pending()) return;
        boolean live = liveSource != null;
        AccessibilityNodeInfo root = null;
        try {
            if (!policy.inTime(SystemClock.elapsedRealtime())) {
                if (live) {
                    if (enabled()) liveHint(livePressed ? "Could not confirm that Gemini Live opened."
                            : "Gemini Live button not found. Open Live manually.");
                    else cancel();
                    return;
                }
                if (panel) {
                    finish(policy.seen() ? "Google window detected. Voice input unconfirmed."
                            : "Google panel not detected. Check your default assistant and Shizuku.");
                    return;
                }
                finish(policy.seen() ? "Voice input button not found. Check it in Gemini."
                        : "Selected app window not found");
                return;
            }
            if (!enabled()) { cancel(); return; }
            root = service.getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) {
                String pkg = root.getPackageName().toString();
                int id = root.getWindowId();
                if (policy.target(pkg)) {
                    observe(pkg, null, id);
                    if (!pending() || service.isPackageExcluded(pkg)) { cancel(); return; }
                    if (live && panel) {
                        checkLivePanel(root, pkg, id);
                        return;
                    }
                    if (panel) {
                        if (AppMicPolicy.panelLeft(panelWindow, pkg, id)) {
                            finish("Window changed. Microphone button left untouched");
                            return;
                        }
                        if (!AppMicPolicy.GOOGLE.equals(pkg) || !hasFloatyControl(root)) {
                            handler.postDelayed(poll, 180L);
                            return;
                        }
                        panelWindow = id;
                    }
                    if (recording.getAsBoolean()) {
                        if (live) { finish("Recording is already active. Live button left untouched."); return; }
                        confirmed = panel;
                        finish(panel ? "Google window open, microphone active" : "Recording already active. Microphone button left untouched");
                        return;
                    }
                    if (panel) {
                        // Give Google time to start listening. Never tap a generic search or a chat window.
                        long wait = panelWaitMs - (SystemClock.elapsedRealtime() - panelSentAt);
                        if (wait > 0L) {
                            handler.postDelayed(poll, Math.min(wait, 230L));
                            return;
                        }
                    }
                    AppMicButton.Result state = panel
                            ? AppMicButton.tryPanel(root, policy, () -> stillActive(pkg, id))
                            : AppMicButton.tryOnce(root, policy, live, () -> stillActive(pkg, id));
                    if (live && state != AppMicButton.Result.WAIT) {
                        if (state == AppMicButton.Result.ACCEPTED) {
                            confirmed = true;
                            finish("The Gemini Live button accepted the tap");
                        } else if (state == AppMicButton.Result.AMBIGUOUS || state == AppMicButton.Result.REJECTED) {
                            liveHint("Could not select the Gemini Live button. Open Live manually.");
                        } else {
                            finish("Live button left untouched");
                        }
                        return;
                    }
                    switch (state) {
                        case ACCEPTED: confirmed = true; finish("Microphone button accepted the click"); return;
                        case REJECTED: finish("Microphone button rejected the click"); return;
                        case ACTIVE: confirmed = true; finish("Voice input is already active"); return;
                        case AMBIGUOUS: finish("More than one microphone button found. Tap the one you want."); return;
                        case CHANGED: cancel(); return;
                        default: break;
                    }
                } else if (!panel && live && policy.waitForLiveLaunch(pkg, SystemClock.elapsedRealtime())) {
                    result = "Waiting for approval to open Gemini in OriginOS";
                } else if (AppMicPolicy.permissionWindow(pkg)
                        || (panel ? AppMicPolicy.panelLeft(panelWindow, pkg, id) : policy.seen())) {
                    finish(live ? "The window changed. Stopped looking for the Live button." : "Window changed. Microphone button left untouched");
                    return;
                }
            }
            handler.postDelayed(poll, ++attempts < 5 ? 210L : 450L);
        } catch (RuntimeException unavailable) {
            finish(live ? "Could not check the Gemini Live button" : "Could not check the microphone button");
        } finally {
            if (root != null) root.recycle();
        }
    }
}
