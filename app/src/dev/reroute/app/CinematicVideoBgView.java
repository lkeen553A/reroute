package dev.reroute.app;

import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

/**
 * Zero-video Obsidian Graphite & Signal Emerald GPU/Canvas atmospheric backdrop.
 * - Android 13+ (API 33+): lightweight SkSL/AGSL RuntimeShader with gyro-reactive brushed slate & emerald depth.
 * - Android 11-12 (API 30-32): crisp multi-layer obsidian graphite & emerald Canvas gradient fallback.
 * - Automatic Battery Saver pause + explicit THEME_STUDIO_MATTE static graphite mode.
 * - Procedural 64x64 anti-banding optical micro-grain + interactive emerald shockwave ripple.
 */
public final class CinematicVideoBgView extends FrameLayout implements SensorEventListener {

    public static final int THEME_GRAPHITE = 0;
    public static final int THEME_CARBON_GLOW = 1;
    public static final int THEME_STUDIO_MATTE = 2;
    public static final int THEME_TITANIUM = THEME_GRAPHITE;
    public static final int THEME_NEBULA = THEME_GRAPHITE;

    // Android 13+ (API 33+) Unified Obsidian Graphite & Signal Emerald SkSL/AGSL GPU Shader:
    //  uTheme == 0.0 -> Graphite Mesh (Obsidian Graphite + subtle Signal Emerald / Seafoam silk ridges)
    //  uTheme == 1.0 -> Carbon Glow   (Deep Charcoal + warm Jade & Amber twilight rim)
    private static final String GRAPHITE_AGSL_SHADER =
            "uniform float2 uRes;\n"
                    + "uniform float uTime;\n"
                    + "uniform float2 uTilt;\n"
                    + "uniform float uEnergy;\n"
                    + "uniform float uRenderMode;\n"
                    + "uniform float uTheme;\n"
                    + "uniform float2 uShockPos;\n"
                    + "uniform float uShockProg;\n"
                    + "half4 main(float2 fragCoord) {\n"
                    + "    float2 safeRes = max(uRes, float2(1.0, 1.0));\n"
                    + "    float2 uv = fragCoord / safeRes;\n"
                    + "    float aspect = safeRes.x / safeRes.y;\n"
                    + "    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);\n"
                    + "    float2 q = p + uTilt * 0.14;\n"
                    + "    float shockGlow = 0.0;\n"
                    + "    if (uShockProg >= 0.0 && uShockProg < 1.0) {\n"
                    + "        float2 sc = float2((uShockPos.x - 0.5) * aspect, uShockPos.y - 0.5);\n"
                    + "        float sd = length(p - sc);\n"
                    + "        float ringR = 0.05 + uShockProg * 0.92;\n"
                    + "        float dd = (sd - ringR) * 19.0;\n"
                    + "        float band = exp(-(dd * dd));\n"
                    + "        float fade = (1.0 - uShockProg) * (1.0 - uShockProg);\n"
                    + "        shockGlow = band * fade;\n"
                    + "        float2 dir = (p - sc) / max(sd, 0.001);\n"
                    + "        q -= dir * shockGlow * 0.024;\n"
                    + "    }\n"
                    + "    float e = clamp(uEnergy, 0.18, 1.0);\n"
                    + "    float t = uTime * 0.16;\n"
                    + "    float w1 = sin(q.x * 2.1 + q.y * 1.4 + t) * cos(q.y * 1.8 - q.x * 1.1 - t * 0.6);\n"
                    + "    float w2 = sin((q.x + w1 * 0.25) * 3.1 - q.y * 2.2 + t * 0.75);\n"
                    + "    float silk = clamp(0.5 + 0.30 * w1 + 0.20 * w2, 0.0, 1.0);\n"
                    + "    // Base deep obsidian graphite gradient\n"
                    + "    float3 baseCol = mix(float3(0.043, 0.056, 0.066), float3(0.031, 0.039, 0.047), smoothstep(0.0, 0.50, uv.y));\n"
                    + "    baseCol = mix(baseCol, float3(0.028, 0.034, 0.041), smoothstep(0.50, 1.0, uv.y));\n"
                    + "    float2 m1 = float2(uv.x - (0.64 + uTilt.x * 0.08 + sin(t * 0.42) * 0.04), uv.y - (0.12 + uTilt.y * 0.04));\n"
                    + "    float g1 = exp(-dot(m1 * float2(1.15, 2.05), m1 * float2(1.15, 2.05)) * 2.4);\n"
                    + "    float2 m2 = float2(uv.x - (0.20 - uTilt.x * 0.06), uv.y - (0.26 + cos(t * 0.36) * 0.03));\n"
                    + "    float g2 = exp(-dot(m2 * float2(1.35, 2.10), m2 * float2(1.35, 2.10)) * 2.8);\n"
                    + "    float rib = (q.x * 0.62 - q.y * 0.58 + 0.14 + w1 * 0.11) * 3.9;\n"
                    + "    float ribbon = exp(-(rib * rib)) * smoothstep(0.72, 0.0, uv.y);\n"
                    + "    float3 emerald = float3(0.042, 0.235, 0.175);\n"
                    + "    float3 seafoam = float3(0.055, 0.195, 0.210);\n"
                    + "    float3 amber   = float3(0.240, 0.155, 0.045);\n"
                    + "    float3 slate   = float3(0.150, 0.210, 0.215);\n"
                    + "    float3 c1 = mix(emerald, seafoam, clamp(uRenderMode * 0.45, 0.0, 0.85));\n"
                    + "    float3 c2 = mix(seafoam, amber, clamp(uTheme, 0.0, 1.0) * 0.72);\n"
                    + "    float3 col = baseCol;\n"
                    + "    col += c1 * g1 * (0.62 + 0.38 * silk) * e;\n"
                    + "    col += c2 * g2 * (0.50 + 0.50 * silk) * e;\n"
                    + "    col += slate * ribbon * (0.12 + 0.10 * silk) * e;\n"
                    + "    float2 vp = (uv - 0.5) * float2(1.06, 0.96);\n"
                    + "    float vig = 1.0 - smoothstep(0.36, 1.0, dot(vp, vp) * 1.38) * 0.30;\n"
                    + "    col *= vig;\n"
                    + "    col += float3(0.20, 0.83, 0.60) * shockGlow * 0.48;\n"
                    + "    float n1 = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);\n"
                    + "    float n2 = fract(sin(dot(fragCoord + float2(17.1, 31.7), float2(39.346, 11.135))) * 24634.6345);\n"
                    + "    col += (n1 + n2 - 1.0) * 0.008;\n"
                    + "    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);\n"
                    + "}\n";

    private static BitmapShader cachedGrainShader;

    private final float dp;
    private final OpticalAtmosphereOverlayView atmosphereOverlay;

    private final SensorManager sensorManager;
    private final Sensor rotationSensor;
    private final PowerManager powerManager;

    private int activeTheme = THEME_GRAPHITE;
    private boolean liveEnabled = true;
    private boolean gyroParallaxEnabled = true;
    private boolean hostResumed = false;
    private boolean sensorRegistered = false;
    private boolean powerSaveReceiverRegistered = false;
    private boolean batterySaverActive = false;

    private boolean hasRefOrientation = false;
    private float refPitch = 0f;
    private float refRoll = 0f;
    private float targetTiltX = 0f;
    private float targetTiltY = 0f;
    private float smoothTiltX = 0f;
    private float smoothTiltY = 0f;
    private float targetEnergy = 1.0f;
    private float smoothEnergy = 1.0f;
    private final float[] rotMatrix = new float[9];
    private final float[] orientAngles = new float[3];
    private long lastDrawMs = 0L;

    private final BroadcastReceiver powerSaveReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshBatterySaverState();
        }
    };

    public CinematicVideoBgView(Context context) {
        super(context);
        this.dp = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(EliteUiComponents.COL_BG);

        powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        batterySaverActive = readBatterySaverNow();

        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        Sensor rot = null;
        if (sensorManager != null) {
            rot = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
            if (rot == null) rot = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }
        rotationSensor = rot;

        atmosphereOverlay = new OpticalAtmosphereOverlayView(context);
        addView(atmosphereOverlay, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public static BitmapShader getSharedOpticalGrainShader() {
        if (cachedGrainShader == null) {
            final int size = 64;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[size * size];
            int seed = 0x51A7F3;
            for (int i = 0; i < pixels.length; i++) {
                seed = seed * 1664525 + 1013904223;
                int v = (seed >>> 24) & 0xFF;
                int alpha = ((seed >>> 16) & 0x07) + 3;
                pixels[i] = (alpha << 24) | (v << 16) | (v << 8) | v;
            }
            bmp.setPixels(pixels, 0, size, 0, 0, size, size);
            cachedGrainShader = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
        return cachedGrainShader;
    }

    private boolean readBatterySaverNow() {
        try {
            return powerManager != null && powerManager.isPowerSaveMode();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isBatterySaverPausingLive() {
        return batterySaverActive;
    }

    private boolean isEffectiveLiveActive() {
        return liveEnabled && !batterySaverActive && activeTheme != THEME_STUDIO_MATTE;
    }

    private void refreshBatterySaverState() {
        boolean nowSaver = readBatterySaverNow();
        if (nowSaver == batterySaverActive) return;
        batterySaverActive = nowSaver;
        applyCurrentVisualMode();
    }

    public int getBackgroundTheme() {
        return activeTheme;
    }

    public void setBackgroundTheme(int theme) {
        int clamped = (theme == THEME_CARBON_GLOW || theme == THEME_STUDIO_MATTE)
                ? theme
                : THEME_GRAPHITE;
        this.activeTheme = clamped;
        applyCurrentVisualMode();
    }

    public boolean isLiveVideoEnabled() {
        return isEffectiveLiveActive();
    }

    public void setActiveEnergy(boolean masterActive) {
        targetEnergy = masterActive ? 1.0f : 0.20f;
        if (!isEffectiveLiveActive()) smoothEnergy = targetEnergy;
        atmosphereOverlay.invalidate();
    }

    public void triggerShockwave(float normX, float normY) {
        atmosphereOverlay.launchShockwave(normX, normY);
    }

    public void setGyroParallaxEnabled(boolean enabled) {
        this.gyroParallaxEnabled = enabled;
        if (!enabled || !isEffectiveLiveActive()) {
            unregisterParallaxSensor();
            targetTiltX = 0f;
            targetTiltY = 0f;
            smoothTiltX = 0f;
            smoothTiltY = 0f;
        } else if (hostResumed) {
            registerParallaxSensor();
        }
    }

    public void setLiveVideoEnabled(boolean enabled) {
        this.liveEnabled = enabled;
        this.targetEnergy = enabled ? 1.0f : 0.20f;
        if (!enabled) this.smoothEnergy = this.targetEnergy;
        applyCurrentVisualMode();
    }

    private void applyCurrentVisualMode() {
        if (isEffectiveLiveActive() && hostResumed) {
            registerParallaxSensor();
            atmosphereOverlay.setAnimating(true);
        } else {
            unregisterParallaxSensor();
            atmosphereOverlay.setAnimating(false);
        }
        atmosphereOverlay.invalidate();
    }

    public void onHostResume() {
        hostResumed = true;
        batterySaverActive = readBatterySaverNow();
        registerPowerSaveReceiver();
        applyCurrentVisualMode();
    }

    public void onHostPause() {
        hostResumed = false;
        unregisterPowerSaveReceiver();
        unregisterParallaxSensor();
        atmosphereOverlay.setAnimating(false);
    }

    public void onHostStop() {
        hostResumed = false;
        unregisterPowerSaveReceiver();
        unregisterParallaxSensor();
        atmosphereOverlay.setAnimating(false);
    }

    public void onHostDestroy() {
        hostResumed = false;
        unregisterPowerSaveReceiver();
        unregisterParallaxSensor();
        atmosphereOverlay.releaseResources();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        onHostDestroy();
    }

    private void registerPowerSaveReceiver() {
        if (powerSaveReceiverRegistered) return;
        try {
            IntentFilter f = new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) {
                getContext().registerReceiver(powerSaveReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                getContext().registerReceiver(powerSaveReceiver, f);
            }
            powerSaveReceiverRegistered = true;
        } catch (Throwable ignored) {
            powerSaveReceiverRegistered = false;
        }
    }

    private void unregisterPowerSaveReceiver() {
        if (!powerSaveReceiverRegistered) return;
        try {
            getContext().unregisterReceiver(powerSaveReceiver);
        } catch (Throwable ignored) {
        }
        powerSaveReceiverRegistered = false;
    }

    private void registerParallaxSensor() {
        if (!gyroParallaxEnabled || sensorRegistered || sensorManager == null || rotationSensor == null) return;
        hasRefOrientation = false;
        try {
            sensorRegistered = sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        } catch (Throwable ignored) {
            sensorRegistered = false;
        }
    }

    private void unregisterParallaxSensor() {
        if (sensorRegistered && sensorManager != null) {
            try {
                sensorManager.unregisterListener(this);
            } catch (Throwable ignored) {
            }
        }
        sensorRegistered = false;
        hasRefOrientation = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || !isEffectiveLiveActive() || !hostResumed) return;
        try {
            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values);
            SensorManager.getOrientation(rotMatrix, orientAngles);
            float pitch = orientAngles[1];
            float roll = orientAngles[2];
            if (!hasRefOrientation) {
                refPitch = pitch;
                refRoll = roll;
                hasRefOrientation = true;
                return;
            }
            refPitch += (pitch - refPitch) * 0.015f;
            refRoll += (roll - refRoll) * 0.015f;
            targetTiltX = -clamp((roll - refRoll) * 2.2f, -1f, 1f);
            targetTiltY = clamp((pitch - refPitch) * 2.2f, -1f, 1f);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void stepParallax() {
        if (!isEffectiveLiveActive()) return;
        float dE = targetEnergy - smoothEnergy;
        boolean energyMoving = Math.abs(dE) > 0.002f;
        smoothEnergy = energyMoving ? (smoothEnergy + dE * 0.08f) : targetEnergy;

        float dx = targetTiltX - smoothTiltX;
        float dy = targetTiltY - smoothTiltY;
        boolean tiltMoved = gyroParallaxEnabled && (Math.abs(dx) > 0.0015f || Math.abs(dy) > 0.0015f);
        if (tiltMoved) {
            smoothTiltX += dx * 0.085f;
            smoothTiltY += dy * 0.085f;
        }

        long nowMs = SystemClock.uptimeMillis();
        boolean interactiveMotion = tiltMoved || energyMoving || atmosphereOverlay.isShockwaveActive();
        if (interactiveMotion || (nowMs - lastDrawMs) >= 33L) {
            lastDrawMs = nowMs;
            atmosphereOverlay.invalidate();
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private final class OpticalAtmosphereOverlayView extends View {
        private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mattePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint topGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bottomScrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grainPaint = new Paint();

        private Object agslShaderObj;
        private boolean agslInitAttempted = false;
        private ValueAnimator frameAnimator;
        private final long startUptimeMs = SystemClock.uptimeMillis();

        private float shockX = 0.5f;
        private float shockY = 0.25f;
        private long shockStartMs = 0L;
        private static final long SHOCK_DURATION_MS = 680L;

        OpticalAtmosphereOverlayView(Context context) {
            super(context);
            grainPaint.setShader(getSharedOpticalGrainShader());
        }

        boolean isShockwaveActive() {
            return shockStartMs > 0L && (SystemClock.uptimeMillis() - shockStartMs) < SHOCK_DURATION_MS;
        }

        void launchShockwave(float nx, float ny) {
            shockX = clamp(nx, 0.05f, 0.95f);
            shockY = clamp(ny, 0.05f, 0.95f);
            shockStartMs = SystemClock.uptimeMillis();
            invalidate();
        }

        void setAnimating(boolean anim) {
            if (anim) {
                if (frameAnimator == null) {
                    frameAnimator = ValueAnimator.ofFloat(0f, 1f);
                    frameAnimator.setDuration(1000L);
                    frameAnimator.setRepeatCount(ValueAnimator.INFINITE);
                    frameAnimator.setInterpolator(new LinearInterpolator());
                    frameAnimator.addUpdateListener(a -> stepParallax());
                }
                if (!frameAnimator.isStarted()) frameAnimator.start();
            } else {
                if (frameAnimator != null) {
                    frameAnimator.cancel();
                }
            }
        }

        void releaseResources() {
            if (frameAnimator != null) {
                frameAnimator.cancel();
                frameAnimator.removeAllUpdateListeners();
                frameAnimator = null;
            }
            agslShaderObj = null;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) return;
            mattePaint.setShader(new LinearGradient(
                    0, 0, w * 0.45f, h,
                    new int[]{0xFF0C1115, 0xFF090B0E, 0xFF07090C},
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP));
            topGlowPaint.setShader(new RadialGradient(
                    w * 0.62f, h * 0.12f, Math.max(w, h) * 0.62f,
                    new int[]{0x2E10B981, 0x1214B8A6, 0x00090B0E},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));
            bottomScrimPaint.setShader(new LinearGradient(
                    0, h * 0.72f, 0, h,
                    new int[]{0x00090B0E, 0xD8090B0E, 0xF4080A0D},
                    new float[]{0f, 0.68f, 1f},
                    Shader.TileMode.CLAMP));
        }

        private void ensureAgslShader() {
            if (agslInitAttempted || Build.VERSION.SDK_INT < 33) return;
            agslInitAttempted = true;
            try {
                agslShaderObj = new RuntimeShader(GRAPHITE_AGSL_SHADER);
            } catch (Throwable ignored) {
                agslShaderObj = null;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            boolean matte = (activeTheme == THEME_STUDIO_MATTE) || batterySaverActive || !liveEnabled;
            if (!matte && Build.VERSION.SDK_INT >= 33) {
                ensureAgslShader();
                if (agslShaderObj instanceof RuntimeShader) {
                    try {
                        RuntimeShader rs = (RuntimeShader) agslShaderObj;
                        float sec = (SystemClock.uptimeMillis() - startUptimeMs) * 0.001f;
                        rs.setFloatUniform("uRes", (float) w, (float) h);
                        rs.setFloatUniform("uTime", sec);
                        rs.setFloatUniform("uTilt", smoothTiltX, smoothTiltY);
                        rs.setFloatUniform("uEnergy", smoothEnergy);
                        rs.setFloatUniform("uRenderMode", (float) EliteUiComponents.getActiveResolvedStyle());
                        rs.setFloatUniform("uTheme", activeTheme == THEME_CARBON_GLOW ? 1.0f : 0.0f);
                        float sp = -1f;
                        if (shockStartMs > 0L) {
                            long dt = SystemClock.uptimeMillis() - shockStartMs;
                            if (dt < SHOCK_DURATION_MS) sp = (float) dt / (float) SHOCK_DURATION_MS;
                            else shockStartMs = 0L;
                        }
                        rs.setFloatUniform("uShockPos", shockX, shockY);
                        rs.setFloatUniform("uShockProg", sp);
                        shaderPaint.setShader(rs);
                        canvas.drawRect(0, 0, w, h, shaderPaint);
                        canvas.drawRect(0, 0, w, h, bottomScrimPaint);
                        return;
                    } catch (Throwable ignored) {
                    }
                }
            }

            // Crisp static / API 30-32 fallback: Obsidian Graphite + subtle emerald ambient depth + anti-banding grain
            canvas.drawRect(0, 0, w, h, mattePaint);
            if (!matte) {
                canvas.drawRect(0, 0, w, h, topGlowPaint);
            }
            canvas.drawRect(0, 0, w, h, bottomScrimPaint);
            canvas.drawRect(0, 0, w, h, grainPaint);
        }
    }
}
