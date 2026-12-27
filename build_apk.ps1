param([switch]$SkipInstall, [switch]$Lite, [switch]$AllowDebugSign, [switch]$MiniScreen)
$ErrorActionPreference = 'Stop'

if (-not $env:JAVA_HOME) {
    $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
}
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$buildTools = Join-Path $sdkRoot "build-tools\35.0.0"
$androidJar = Join-Path $sdkRoot "platforms\android-34\android.jar"
$debugKeystore = Join-Path $env:USERPROFILE ".android\debug.keystore"
$adbExe = Join-Path $sdkRoot "platform-tools\adb.exe"

$repoRoot = $PSScriptRoot

# Load release signing config from signing.properties (ignored by git)
$signingPropsFile = Join-Path $repoRoot "signing.properties"
$releaseKs = $null
$releaseAlias = $null
$releaseStorePass = $null
$releaseKeyPass = $null
if (Test-Path -LiteralPath $signingPropsFile) {
    $props = @{}
    foreach ($line in (Get-Content -LiteralPath $signingPropsFile -Encoding UTF8)) {
        if ($line -match '^\s*([^#=]+?)\s*=\s*(.+?)\s*$') {
            $props[$matches[1]] = $matches[2]
        }
    }
    if ($props['storeFile']) {
        $candidateKs = $props['storeFile']
        if (-not [System.IO.Path]::IsPathRooted($candidateKs)) {
            $candidateKs = Join-Path $repoRoot $candidateKs
        }
        if ((Test-Path -LiteralPath $candidateKs) -and $props['storePassword']) {
            $releaseKs = $candidateKs
            $releaseAlias = $props['keyAlias']
            $releaseStorePass = $props['storePassword']
            $releaseKeyPass = if ($props['keyPassword']) { $props['keyPassword'] } else { $props['storePassword'] }
        }
    }
}
if (-not $releaseKs -and (-not $AllowDebugSign)) {
    throw "Release signing config not found ($signingPropsFile). Generate keystore/release.jks & signing.properties or pass -AllowDebugSign for local dev."
}

$manifestPath = Join-Path $repoRoot "app\AndroidManifest.xml"
$manifestXml = Get-Content -LiteralPath $manifestPath -Raw -Encoding UTF8
$vCode = if ($manifestXml -match 'android:versionCode="(\d+)"') { [int]$matches[1] } else { 100 }
$vName = if ($manifestXml -match 'android:versionName="([^"]+)"') { $matches[1] } else { "1.0.0" }
$shortVer = ($vName -split '-')[0]
$flavorLabel = if ($Lite) { "Reroute Lite" } else { "Reroute" }
Write-Host "=== Building $flavorLabel v$shortVer (versionCode=$vCode) ==="

$outDir = Join-Path $repoRoot "build_temp"
if ($MiniScreen) {
    $SkipInstall = $true
    $outDir = Join-Path $repoRoot ("build\miniscreen\" + [Guid]::NewGuid().ToString("N"))
}
if (Test-Path -LiteralPath $outDir) { Remove-Item -Recurse -Force $outDir }
New-Item -ItemType Directory -Force -Path "$outDir\classes" | Out-Null
New-Item -ItemType Directory -Force -Path "$outDir\res" | Out-Null

$effectiveResDir = Join-Path $repoRoot "app\res"
$effectiveAssetsDir = Join-Path $repoRoot "app\assets"
$effectiveManifest = $manifestPath
if ($Lite) {
    Write-Host "0. Staging Lite resources, assets & manifest (stripping ONNX / AI Studio / Style Studio)..."
    $effectiveResDir = "$outDir\lite_res"
    $effectiveAssetsDir = "$outDir\lite_assets"
    Copy-Item -Recurse -Force (Join-Path $repoRoot "app\res") $effectiveResDir
    Copy-Item -Recurse -Force (Join-Path $repoRoot "app\assets") $effectiveAssetsDir

    if (Test-Path "$effectiveAssetsDir\packs") { Remove-Item -Recurse -Force "$effectiveAssetsDir\packs" }
    foreach ($rmGlob in @(
        "$effectiveResDir\font\manrope_*.ttf",
        "$effectiveResDir\font\jetbrains_mono_*.ttf",
        "$effectiveAssetsDir\super-resolution-10.onnx",
        "$effectiveAssetsDir\model-notices.txt",
        "$effectiveAssetsDir\appfilter.xml",
        "$effectiveAssetsDir\aurora_index.txt",
        "$effectiveResDir\raw\clip_bpe_pack.bin",
        "$effectiveResDir\drawable-nodpi\anime_*.webp",
        "$effectiveResDir\drawable-nodpi\anime_*.png",
        "$effectiveResDir\drawable-nodpi\aurora_*.png",
        "$effectiveResDir\drawable-nodpi\aurora_*.webp",
        "$effectiveResDir\drawable-nodpi\lumi_*.png",
        "$effectiveResDir\drawable-nodpi\lumi_*.webp",
        "$effectiveResDir\drawable-nodpi\glyph_*.png",
        "$effectiveResDir\drawable-nodpi\glyph_*.webp",
        "$effectiveResDir\drawable\lumi_*.xml",
        "$effectiveResDir\layout\lumi_*.xml",
        "$effectiveResDir\xml\lumi_*.xml",
        "$effectiveResDir\xml\appfilter.xml",
        "$effectiveResDir\xml\drawable.xml"
    )) {
        Get-Item -Path $rmGlob -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
    }
    if ((Test-Path "$effectiveResDir\raw") -and (@(Get-ChildItem "$effectiveResDir\raw").Count -eq 0)) {
        Remove-Item -Recurse -Force "$effectiveResDir\raw"
    }

    $strFile = "$effectiveResDir\values\strings.xml"
    if (Test-Path $strFile) {
        $sTxt = Get-Content $strFile -Raw -Encoding UTF8
        $sTxt = $sTxt -replace '<string name="app_name">Reroute</string>', '<string name="app_name">Reroute Lite</string>'
        [System.IO.File]::WriteAllText($strFile, $sTxt, [System.Text.UTF8Encoding]::new($false))
    }

    $liteMan = $manifestXml
    $liteMan = [regex]::Replace($liteMan, '(?s)<activity\s+android:name="\.(AudioNotesActivity|PhotoDetailActivity)".*?</activity>', '')
    $liteMan = $liteMan -replace 'android:versionName="([^"]+)"', ('android:versionName="' + $shortVer + '-lite"')
    $liteMan = [regex]::Replace($liteMan, '(?s)<activity\s+android:name="\.PersonalizationActivity".*?</activity>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<activity\s+android:name="\.AiEraserActivity".*?</activity>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<service\s+android:name="\.ModelDownloadService"[^>]*/>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<service\s+android:name="\.WakeWordService"[^>]*/>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<service\s+android:name="\.DnsToggleTileService".*?</service>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<service\s+android:name="\.CaffeineTileService".*?</service>', '')
    $liteMan = [regex]::Replace($liteMan, '(?s)<receiver\s+android:name="\.GlassHome[^"]*".*?</receiver>', '')
    $effectiveManifest = "$outDir\AndroidManifest_lite.xml"
    [System.IO.File]::WriteAllText($effectiveManifest, $liteMan, [System.Text.UTF8Encoding]::new($false))
}

if ($MiniScreen) {
    if (!$Lite) {
        $effectiveResDir = "$outDir\mini_res"
        Copy-Item -Recurse -LiteralPath (Join-Path $repoRoot "app\res") -Destination $effectiveResDir
    }
    & (Join-Path $repoRoot "tools\prepare_miniscreen.ps1") -StagingDirectory $effectiveResDir
    $variantXml = [IO.File]::ReadAllText($effectiveManifest) -replace 'android:versionName="([^"]+)"', ('android:versionName="$1-mini"')
    $effectiveManifest = "$outDir\AndroidManifest_mini.xml"
    [IO.File]::WriteAllText($effectiveManifest, $variantXml, [Text.UTF8Encoding]::new($false))
    $shortVer += '-mini'
}

Write-Host "1. AAPT2 compile..."
& "$buildTools\aapt2.exe" compile --dir $effectiveResDir -o "$outDir\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "2. AAPT2 link..."
& "$buildTools\aapt2.exe" link -o "$outDir\unsigned.apk" -I $androidJar "$outDir\res.zip" `
    -A $effectiveAssetsDir `
    --manifest $effectiveManifest `
    --java "$outDir\gen" `
    --proguard "$outDir\aapt_rules.pro"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

# Normalize Windows backslash ZIP entry names to POSIX '/' so AssetManager.open("docs/GUIDE.md") works reliably
$fixZipJava = "$outDir\FixZipSlashes.java"
@'
import java.io.*;
import java.util.*;
import java.util.zip.*;
public class FixZipSlashes {
    public static void main(String[] a) throws Exception {
        File src = new File(a[0]), dst = new File(a[1]);
        int fixed = 0;
        try (ZipFile zf = new ZipFile(src); ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(dst))) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (name.indexOf('\\') >= 0) { name = name.replace('\\', '/'); fixed++; }
                ZipEntry ne = new ZipEntry(name);
                ne.setTime(e.getTime());
                ne.setMethod(e.getMethod());
                if (e.getMethod() == ZipEntry.STORED) {
                    ne.setSize(e.getSize());
                    ne.setCompressedSize(e.getSize());
                    ne.setCrc(e.getCrc());
                }
                zos.putNextEntry(ne);
                try (InputStream is = zf.getInputStream(e)) { is.transferTo(zos); }
                zos.closeEntry();
            }
        }
        System.out.println("2b. Normalized backslash ZIP asset paths: " + fixed);
    }
}
'@ | Set-Content -Path $fixZipJava -Encoding ASCII
& java.exe $fixZipJava "$outDir\unsigned.apk" "$outDir\unsigned_fixed.apk"
if ($LASTEXITCODE -ne 0) { throw "FixZipSlashes failed" }
Move-Item -Force "$outDir\unsigned_fixed.apk" "$outDir\unsigned.apk"

Write-Host "3. Javac..."
$shizukuJar = Join-Path $repoRoot "app\libs\shizuku.jar"
$hiddenApiJar = Join-Path $repoRoot "app\libs\hiddenapibypass.jar"
$onnxJar = Join-Path $repoRoot "app\libs\onnxruntime.jar"

if ($Lite) {
    $liteSrc = "$outDir\lite_src\dev\reroute\app"
    New-Item -ItemType Directory -Force -Path $liteSrc | Out-Null
    @'
package dev.reroute.app;
public final class BuildFlavor {
    public static final boolean IS_LITE = true;
    public static final boolean IS_FDROID = false;
    private BuildFlavor() {}
}
'@ | Set-Content -Path "$liteSrc\BuildFlavor.java" -Encoding ASCII
    @'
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
'@ | Set-Content -Path "$liteSrc\AiModelManager.java" -Encoding ASCII
    @'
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
    public static java.io.File getTemplatesFile(android.content.Context c) { return new java.io.File(c.getFilesDir(), "wakeword_templates.bin"); }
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
'@ | Set-Content -Path "$liteSrc\CustomWakeWordEngine.java" -Encoding ASCII
    @'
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
'@ | Set-Content -Path "$liteSrc\WakeWordService.java" -Encoding ASCII
    @'
package dev.reroute.app;
public class AiEraserActivity extends android.app.Activity {
    public static final String EXTRA_INITIAL_TOOL = "extra_initial_tool";
    public static final String TOOL_SMART = "smart";
    public static final String TOOL_PEOPLE = "people";
    public static final String TOOL_PRIVACY = "privacy";
    public static final String TOOL_SCENE = "scene";
}
'@ | Set-Content -Path "$liteSrc\AiEraserActivity.java" -Encoding ASCII
    @'
package dev.reroute.app;
public class PersonalizationActivity extends android.app.Activity {
    public static final String EXTRA_PAGE = "extra_page";
    public static final String EXTRA_ANIME_PACK = "extra_anime_pack";
    public static final int WALLPAPER = 0;
    public static final int ICONS = 1;
    public static final int LAYOUT = 2;
    public static final int FONTS = 3;
}
'@ | Set-Content -Path "$liteSrc\PersonalizationActivity.java" -Encoding ASCII
    @'
package dev.reroute.app;
enum IconPack {
    ;
    android.net.Uri uri() { return android.net.Uri.EMPTY; }
    java.io.File local(android.content.Context c) { return null; }
}
'@ | Set-Content -Path "$liteSrc\IconPack.java" -Encoding ASCII
    @'
package dev.reroute.app;
final class AnimeChibiPack {
    static java.io.File resolveInstallUri(android.content.Context c, android.net.Uri u) { return null; }
    private AnimeChibiPack() {}
}
'@ | Set-Content -Path "$liteSrc\AnimeChibiPack.java" -Encoding ASCII
    @'
package dev.reroute.app;
import android.content.Context;
public final class LocalCrashLog {
    public static void installCrashHandler(Context c) {}
    public static String getLastCrashSummaryForReport(Context c) { return ""; }
}
'@ | Set-Content -Path "$liteSrc\LocalCrashLog.java" -Encoding ASCII

    $liteExclude = @(
        'LocalCrashLog.java', 'AudioNotesActivity.java', 'AudioDecoder.java', 'PhotoDetailActivity.java',
        'BuildFlavor.java',
        'AiDiffusionUltraEngine.java', 'AiEraserActivity.java', 'AiEraserCanvasView.java',
        'AiEraserEngine.java', 'AiModelManager.java', 'AiPromptPresets.java',
        'AiSmartSegmenter.java', 'ClipBpeTokenizer.java', 'ModelDownloadService.java',
        'OnnxUnetCompatPatcher.java',
        'PersonalizationActivity.java', 'StudioArt.java', 'StudioIcon.java',
        'StudioMedia.java', 'StudioPreview.java', 'StudioStyle.java',
        'AnimeChibiPack.java', 'ExternalIconPack.java', 'IconPack.java',
        'IconRecipe.java', 'GlassHome.java', 'HomeGrid.java',
        'CustomWakeWordEngine.java', 'WakeWordService.java'
    )
    $repoJava = @(Get-ChildItem -Path "$repoRoot\app\src" -Recurse -Filter "*.java" | Where-Object { $liteExclude -notcontains $_.Name } | Select-Object -ExpandProperty FullName)
    $genJava = @(Get-ChildItem -Path "$outDir\gen", "$outDir\lite_src" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName)
    $javaSources = @($repoJava + $genJava)
    $cp = "$androidJar;$shizukuJar;$hiddenApiJar"
    $r8Inputs = @("$outDir\app_classes.jar", $shizukuJar, $hiddenApiJar)
} else {
    $javaSources = @(Get-ChildItem -Path "$repoRoot\app\src", "$outDir\gen" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName)
    $cp = "$androidJar;$shizukuJar;$hiddenApiJar;$onnxJar"
    $r8Inputs = @("$outDir\app_classes.jar", $shizukuJar, $hiddenApiJar, $onnxJar)
}

$apkSigJar = Join-Path $repoRoot "app\libs\apksig-8.7.2.jar"
$cp += ";$apkSigJar"
$r8Inputs += $apkSigJar
javac.exe -source 11 -target 11 -encoding UTF-8 -cp $cp -d "$outDir\classes" $javaSources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "4. R8 release optimization & DEX..."
jar.exe cf "$outDir\app_classes.jar" -C "$outDir\classes" .
if ($LASTEXITCODE -ne 0) { throw "jar pack failed" }
& java.exe -cp "$buildTools\lib\d8.jar" com.android.tools.r8.R8 `
    --release `
    --min-api 30 `
    --lib $androidJar `
    --pg-conf "$outDir\aapt_rules.pro" `
    --pg-conf "$repoRoot\app\proguard-rules.pro" `
    --pg-map-output "$outDir\mapping.txt" `
    --output "$outDir" `
    @r8Inputs
if ($LASTEXITCODE -ne 0) { throw "R8 optimization failed" }
if (-not (Test-Path "$outDir\classes.dex")) { throw "classes.dex was not generated" }

Write-Host "4b. D8 debug DEX..."
$dbgOut = "$outDir\debug_dex"
New-Item -ItemType Directory -Force -Path $dbgOut | Out-Null
& java.exe -cp "$buildTools\lib\d8.jar" com.android.tools.r8.D8 `
    --debug `
    --min-api 30 `
    --lib $androidJar `
    --output "$dbgOut" `
    @r8Inputs
if ($LASTEXITCODE -ne 0) { throw "D8 debug DEX failed" }

Copy-Item "$outDir\unsigned.apk" "$outDir\unsigned_debug.apk" -Force
jar.exe uf "$outDir\unsigned.apk" -C "$outDir" classes.dex
if ($LASTEXITCODE -ne 0) { throw "jar add classes.dex failed" }
jar.exe uf "$outDir\unsigned_debug.apk" -C "$dbgOut" classes.dex
if ($LASTEXITCODE -ne 0) { throw "jar add debug classes.dex failed" }

if (-not $Lite) {
    Write-Host "5. Packaging release & debug APKs (with ARM64 ONNX Runtime native libs)..."
    $nativeStage = "$outDir\native_stage\lib\arm64-v8a"
    New-Item -ItemType Directory -Force -Path $nativeStage | Out-Null
    Copy-Item "$repoRoot\app\jniLibs\arm64-v8a\*.so" $nativeStage -Force
    jar.exe uf "$outDir\unsigned.apk" -C "$outDir\native_stage" lib
    if ($LASTEXITCODE -ne 0) { throw "jar add native libs failed" }
    jar.exe uf "$outDir\unsigned_debug.apk" -C "$outDir\native_stage" lib
    if ($LASTEXITCODE -ne 0) { throw "jar add debug native libs failed" }
} else {
    Write-Host "5. Packaging lightweight Reroute Lite APKs (zero native ONNX libs)..."
}

& "$buildTools\zipalign.exe" -f -p 4 "$outDir\unsigned.apk" "$outDir\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign release failed" }
& "$buildTools\zipalign.exe" -f -p 4 "$outDir\unsigned_debug.apk" "$outDir\aligned_debug.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign debug failed" }

$releasesDir = Join-Path $repoRoot "releases"
New-Item -ItemType Directory -Force -Path $releasesDir | Out-Null

if ($Lite) {
    $apkRelease = Join-Path $releasesDir "Reroute_Lite_v${shortVer}_release.apk"
    $apkDebug   = Join-Path $releasesDir "Reroute_Lite_v${shortVer}_debug.apk"
} else {
    $apkRelease = Join-Path $releasesDir "Reroute_v${shortVer}_release.apk"
    $apkDebug   = Join-Path $releasesDir "Reroute_v${shortVer}_debug.apk"
}

if ($releaseKs) {
    $signArgs = @(
        "sign",
        "--v1-signing-enabled", "true",
        "--v2-signing-enabled", "true",
        "--v3-signing-enabled", "true",
        "--v4-signing-enabled", "false",
        "--ks", $releaseKs,
        "--ks-pass", "pass:$releaseStorePass",
        "--key-pass", "pass:$releaseKeyPass"
    )
    if ($releaseAlias) { $signArgs += @("--ks-key-alias", $releaseAlias) }
    & "$buildTools\apksigner.bat" @signArgs --out $apkRelease "$outDir\aligned.apk"
    if ($LASTEXITCODE -ne 0) { throw "apksigner release failed" }
    $certInfo = & "$buildTools\apksigner.bat" verify --print-certs $apkRelease
    if ($LASTEXITCODE -ne 0) { throw "apksigner verify release failed" }
    if (($certInfo -join "`n") -match 'CN=Android Debug') { throw "Release APK unexpectedly signed with Android Debug key!" }
    Write-Host "Signed release APK with release keystore: $(($certInfo | Where-Object { $_ -like 'Signer #1 certificate DN:*' }) -join '; ')"
} else {
    Write-Warning "Signing release APK with debug.keystore (-AllowDebugSign was specified)!"
    & "$buildTools\apksigner.bat" sign --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --ks $debugKeystore --ks-pass pass:android --key-pass pass:android --out $apkRelease "$outDir\aligned.apk"
    if ($LASTEXITCODE -ne 0) { throw "apksigner release (debug key) failed" }
}
& "$buildTools\apksigner.bat" sign --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --ks $debugKeystore --ks-pass pass:android --key-pass pass:android --out $apkDebug "$outDir\aligned_debug.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner debug failed" }

if (Test-Path "$outDir\mapping.txt") {
    $mapDst = if ($Lite) { Join-Path $releasesDir "mapping_lite_v$shortVer.txt" } else { Join-Path $releasesDir "mapping_v$shortVer.txt" }
    Copy-Item "$outDir\mapping.txt" $mapDst -Force
    Write-Host "Saved local R8 mapping: $mapDst"
}

$apkBytes = (Get-Item $apkRelease).Length
$apkMb = [math]::Round($apkBytes / 1MB, 2)
$apkSha256 = (Get-FileHash -Path $apkRelease -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Host "Release APK: $apkRelease ($apkMb MB / $apkBytes bytes, SHA-256: $apkSha256)"
Write-Host "Debug APK:   $apkDebug"

Remove-Item -Recurse -Force $outDir

if (-not $SkipInstall) {
    Write-Host "6. Detecting active ADB device & installing..."
    $devLines = @(& $adbExe devices | Select-Object -Skip 1 | Where-Object { $_ -match '^\S+\s+device\b' })
    if ($devLines.Count -gt 0) {
        $serial = ($devLines[0] -split '\s+')[0]
        Write-Host "   Target device: $serial"
        & $adbExe -s $serial install -r $apkRelease
        if ($LASTEXITCODE -ne 0) { throw "adb install failed on $serial" }
    } else {
        throw "No online ADB device found. Re-run with -SkipInstall if building offline."
    }
}
Write-Host "BUILD COMPLETED SUCCESSFULLY!"
