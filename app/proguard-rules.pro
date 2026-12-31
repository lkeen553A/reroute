# R8 / ProGuard release optimization rules for Reroute
-allowaccessmodification
-repackageclasses 'r'
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,SourceFile,LineNumberTable

# Keep all Android application components & entry points
-keep public class * extends android.app.Application
-keep class dev.reroute.app.RerouteApp { *; }
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.accessibilityservice.AccessibilityService {
    public *;
    protected void onServiceConnected();
    protected void dump(java.io.FileDescriptor, java.io.PrintWriter, java.lang.String[]);
}
-keep public class * extends android.service.quicksettings.TileService {
    public *;
}
-keep public class * extends android.service.notification.NotificationListenerService {
    public *;
}
-keep class dev.reroute.app.IconBadgeEngine { *; }
-keep class dev.reroute.app.IconBadgeEngine$* { *; }
-keep class dev.reroute.app.HomeBadgeOverlayController { *; }
-keep class dev.reroute.app.HomeBadgeOverlayController$* { *; }
-keep public class * extends android.service.voice.VoiceInteractionService {
    public *;
}
-keep public class * extends android.service.voice.VoiceInteractionSessionService {
    public *;
}
-keep public class * extends android.service.voice.VoiceInteractionSession {
    public *;
}

# Keep custom Views & sensor callbacks invoked by Android runtime
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keep class dev.reroute.app.CinematicVideoBgView { *; }
-keep class dev.reroute.app.AppTypography { *; }
-keep class dev.reroute.app.SetupGuideDialog { *; }
-keep class dev.reroute.app.SetupGuideDialog$* { *; }
-keep class dev.reroute.app.OriginOsTweaksEngine { *; }
-keep class dev.reroute.app.OriginOsTweaksEngine$* { *; }
-keep class dev.reroute.app.OriginOsLabDialogs { *; }
-keep class dev.reroute.app.OriginOsLabDialogs$* { *; }
-keep class dev.reroute.app.ChargingMonitorEngine { *; }
-keep class dev.reroute.app.ChargingMonitorEngine$* { *; }
-keep class dev.reroute.app.AgpsManager { *; }
-keep class dev.reroute.app.AgpsManager$* { *; }
-keep class dev.reroute.app.AiCloudDiagnosticsEngine { *; }
-keep class dev.reroute.app.AiCloudDiagnosticsEngine$* { *; }
-keep class dev.reroute.app.MasterToggleTileService { *; }
-keep class dev.reroute.app.DnsToggleTileService { *; }
-keep class dev.reroute.app.SettingsBackupHelper { *; }
-keep class dev.reroute.app.EliteUiComponents$ChargingCurveView { *; }
-keep class dev.reroute.app.UpdateNotificationHelper { *; }
-keep class dev.reroute.app.UpdateAlarmReceiver { *; }
-keep class dev.reroute.app.UpdateCheckJobService { *; }
-keep class dev.reroute.app.RerouteWidgetProvider { *; }
-keep class dev.reroute.app.GeminiDoctorDialog { *; }
-keep class dev.reroute.app.GeminiDoctorDialog$* { *; }
-keep public class * extends android.app.job.JobService {
    public *;
}
-keep class * extends android.location.GnssStatus$Callback {
    public *;
}
-keepclassmembers class * implements android.location.LocationListener {
    public *;
}
-keep class dev.reroute.app.BackTapDetector { *; }
-keep class dev.reroute.app.BottomPillOverlayController { *; }
-keep class dev.reroute.app.BottomPillOverlayController$* { *; }
-keep class dev.reroute.app.BottomPillContextHelper { *; }
-keep class dev.reroute.app.PowerButtonCycleHelper { *; }
-keep class dev.reroute.app.PowerButtonCycleHelper$* { *; }
-keep class dev.reroute.app.LocalCrashLog { *; }
-keep class dev.reroute.app.VoiceAssistInvoker { *; }
-keep class dev.reroute.app.GeminiPowerService {
    public static *;
}
-keep class dev.reroute.app.TriggerActivity {
    public static *;
}
-keep class dev.reroute.app.AppUpdateManager { *; }
-keep class dev.reroute.app.AppUpdateManager$* { *; }

# Keep SensorEventListener callbacks
-keepclassmembers class * implements android.hardware.SensorEventListener {
    public void onSensorChanged(android.hardware.SensorEvent);
    public void onAccuracyChanged(android.hardware.Sensor, int);
}

# Keep Shizuku Binder AIDL interfaces, providers, UserService, and parcelables
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class * implements android.os.IInterface { *; }
-keep class dev.reroute.app.IShizukuShellBridge { *; }
-keep class dev.reroute.app.IShizukuShellBridge$* { *; }
-keep class dev.reroute.app.ShizukuUserService {
    public <init>(...);
    *;
}
-keep class dev.reroute.app.ShizukuHelper { *; }
-keep class dev.reroute.app.ShizukuHelper$* { *; }
-keep class dev.reroute.app.HapticEngine { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Keep LSPosed HiddenApiBypass (uses Unsafe / JNI reflection internally)
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn org.lsposed.hiddenapibypass.**
-dontwarn sun.misc.Unsafe
-dontwarn dalvik.system.**

# Keep ONNX Runtime Java/JNI bindings & native methods intact (called by libonnxruntime4j_jni.so)
-keep class ai.onnxruntime.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-dontwarn ai.onnxruntime.**

# Keep JSON data models & Offline AI Studio classes
-keep class dev.reroute.app.StudioNews { *; }
-keep class dev.reroute.app.StudioNews$* { *; }
-keep class dev.reroute.app.AiModelManager { *; }
-keep class dev.reroute.app.AiModelManager$* { *; }
-keep class dev.reroute.app.AiEraserEngine { *; }
-keep class dev.reroute.app.AiEraserEngine$* { *; }
-keep class dev.reroute.app.AiSmartSegmenter { *; }
-keep class dev.reroute.app.AiSmartSegmenter$* { *; }
-keep class dev.reroute.app.AiDiffusionUltraEngine { *; }
-keep class dev.reroute.app.AiDiffusionUltraEngine$* { *; }
-keep class dev.reroute.app.AiEraserCanvasView { *; }
-keep class dev.reroute.app.AiEraserCanvasView$* { *; }
-keep class dev.reroute.app.AiEraserActivity { *; }
-keep class dev.reroute.app.AiEraserActivity$* { *; }
-keep class dev.reroute.app.ModelDownloadService { *; }
-keep class dev.reroute.app.ModelDownloadService$* { *; }
-keep class dev.reroute.app.BottomPillUiSection { *; }
-keep class dev.reroute.app.BottomPillUiSection$* { *; }
-keep class dev.reroute.app.InfoModalsHelper { *; }
-keep class dev.reroute.app.InfoModalsHelper$* { *; }
-keep class dev.reroute.app.PocketShortcuts { *; }
-keep class dev.reroute.app.AutoStartAutomationEngine { *; }
-keep class dev.reroute.app.DeviceToolsActivity { *; }
-keep class dev.reroute.app.ApkInstallActivity { *; }
-keep class dev.reroute.app.ApkInstallActivity$* { *; }
-keep class dev.reroute.app.WakeWordService { *; }

# Hidden Android APIs referenced via reflection in VoiceAssistInvoker / ShizukuHelper
-dontwarn android.os.ServiceManager
-dontwarn com.android.internal.app.IVoiceInteractionManagerService
-dontwarn com.android.internal.app.IVoiceInteractionManagerService$Stub
-dontwarn android.os.SystemProperties
-dontwarn android.app.ActivityThread
-dontwarn android.content.pm.IPackageManager
-dontwarn android.os.IInterface
-dontwarn android.view.IWindowManager
-dontwarn android.media.IAudioService
-dontwarn android.media.IAudioService$Stub

# Keep isolated OEM interception drivers & Declarative Profiles
-keep class dev.reroute.app.drivers.** { *; }

# Keep R resource identifiers referenced dynamically
-keepclassmembers class **.R$* {
    public static <fields>;
}
