package dev.reroute.app;

public final class AiModelManager {
    public interface DownloadCallback {
        void onProgress(long done, long total, int speedKb, String stage);
        void onComplete(boolean ok, String message);
    }
    public static boolean isSuiteReady(android.content.Context c) { return false; }
    public static boolean isUltraReady(android.content.Context c) { return false; }
    public static boolean isKwsReady(android.content.Context c) { return false; }
    public static long getMissingKwsBytes(android.content.Context c) { return 0L; }
    public static boolean isDownloading() { return false; }
    public static void cancelDownload() {}
    public static void addDownloadListener(DownloadCallback cb) {}
    public static void removeDownloadListener(DownloadCallback cb) {}
    public static void downloadKwsAsync(android.content.Context c, DownloadCallback cb) {}
    private AiModelManager() {}
}
