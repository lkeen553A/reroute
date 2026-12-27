package dev.reroute.app;

public final class CustomWakeWordEngine {
    public static final int SAMPLE_RATE = 16000;
    public static final int VAD_CHUNK_SAMPLES = 512;
    public static final class StreamTelemetry {
        public float vadProb, matchScore, firstHalfScore, secondHalfScore, threshold, bgBaseline;
        public boolean speechActive, triggered, ecoSkippedOnnx, speakerMediaBoosted;
        public long inferMs;
        public int onnxCallsPerSec, activeBatchMs;
    }
    public static java.io.File getTemplatesFile(android.content.Context c) {
        return new java.io.File(c.getFilesDir(), "wakeword_templates.bin");
    }
    public static WakeWordMatcher.TemplateBundle loadSavedTemplates(android.content.Context c) { return null; }
    public boolean initialize(android.content.Context c) { return false; }
    public void resetStream() {}
    public void release() {}
    public static final class EnrollmentSample {
        public float[][] embeddings;
        public float[][] spectralContour;
    }
    public float runVadChunk(short[] p) { return 0f; }
    public EnrollmentSample extractEnrollmentSample(short[] p) { return null; }
    public float[][] extractEnrollmentTemplate(short[] p) { return null; }
}
