package dev.reroute.app;

public class WakeWordService {
    public static final int MODE_ZERO_DRAIN_WINDOW = 0;
    public static final int MODE_HYBRID_SMART = 0;
    public static final int MODE_SCREEN_ON_ONLY = 1;
    public static final int MODE_ALWAYS_24_7 = 2;
    public static final int MODE_SCREEN_ON = 0;
    public static final int MODE_CHARGING_BT = 1;
    public interface LiveListener { void onTelemetry(CustomWakeWordEngine.StreamTelemetry t, String s); }
    public static void setLiveListener(LiveListener l) {}
    public static void setStatusListener(Runnable r) {}
    public static int getLastMicLevelPct() { return 0; }
    public static void setEnrollmentAudioSessionId(int sid) {}
    public static void setEnrollmentPaused(android.content.Context c, boolean p) {}
    public static void onEnrollmentFinished(android.content.Context c, boolean ok) {}
    public static void waitForCaptureStopped(long ms) {}
    public static boolean isRunning() { return false; }
    public static boolean isActivelyListening() { return false; }
    static void pauseForAssistant() {}
    static boolean isLocalVoiceSession(int sessionId) { return false; }
    public static boolean shouldServiceRun(android.content.Context c) { return false; }
    public static boolean isDigitalSilence(short[] pcm, int count) { return true; }
    public static String getLastStatusText() { return "Unavailable in Lite"; }
    public static int getTriggerCount() { return 0; }
    public static boolean hasPendingFalsePositiveSample() { return false; }
    public static boolean markLastTriggerAsFalsePositive(android.content.Context c) { return false; }
    public static void syncState(android.content.Context c) {}
    public static void stopServiceSafe(android.content.Context c) {}
    public static void onScreenStateChanged(boolean on) {}
    public static void onUserUnlocked() {}
    public static void onLauncherEntered() {}
    public static void onVoiceUiOpened() {}
    public static void onForegroundContextChanged() {}
}
