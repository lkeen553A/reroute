![Reroute Banner](fastlane/metadata/android/en-US/images/featureGraphic.png)

<p align="center">
  <strong>English</strong> · <a href="README_RU.md">Русский</a> · <a href="README_ZH.md">简体中文</a>
</p>

# Reroute

**No-root hardware button remapper, AI assistant bridge, push notification unlocker, and utility suite for Chinese-ROM Android phones (OriginOS & ColorOS).**

[![Release](https://img.shields.io/github/v/release/lkeen553A/reroute?style=flat-square&color=10B981)](https://github.com/lkeen553A/reroute/releases/latest)
[![F-Droid Repo](https://img.shields.io/badge/F--Droid-Official%20Repo-10B981?style=flat-square)](https://lkeen553A.github.io/reroute/)
[![Obtainium](https://img.shields.io/badge/Obtainium-1--Tap%20Add-34D399?style=flat-square)](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
[![Telegram](https://img.shields.io/badge/Telegram-%40reroute__app-26A5E4?style=flat-square)](https://t.me/reroute_app)
[![YouTube Shorts](https://img.shields.io/badge/YouTube-Demos-FF0000?style=flat-square)](https://www.youtube.com/@reroute_android)
[![License: MIT](https://img.shields.io/badge/License-MIT-34D399?style=flat-square)](LICENSE)
[![Zero Telemetry](https://img.shields.io/badge/Telemetry-Zero-0D9488?style=flat-square)](#privacy--zero-telemetry)
[![VirusTotal Lite](https://img.shields.io/badge/VirusTotal%20Lite-0%2F65%20Clean-10B981?style=flat-square)](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection)
[![VirusTotal Full](https://img.shields.io/badge/VirusTotal%20Full-67%2F68%20Clean-10B981?style=flat-square)](https://www.virustotal.com/gui/file/2b6c5869bff5377509b5df8ae2ac4759a6966466ef278b2a3521c1f981958577)

> **Install & Auto-Updates:**
> - **Official F-Droid Repository (F-Droid / Droid-ify / Neo Store):** Open [lkeen553A.github.io/reroute](https://lkeen553A.github.io/reroute/) (1-tap add & QR code) or add `https://lkeen553A.github.io/reroute/fdroid/repo?fingerprint=B1787D166BA0336E9F8AEE727ABFBFAA60C0D399AC0AF4A86B314BD495B9D509`
> - **Obtainium (1-Tap):** [Add Reroute to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
> - **Direct Signed APKs:** Grab **Lite (`~703 KB`, universal, 0/65 VirusTotal clean)** or **Full (`13.4 MB`, arm64 w/ ONNX AI)** from [GitHub Releases](https://github.com/lkeen553A/reroute/releases/latest)
> - **Video Walkthrough (YouTube):** [Full 47s Demo (OriginOS & ColorOS)](https://youtu.be/WvKw7zb1R9I) · [Short: Power → Gemini](https://youtube.com/shorts/6UlZGGrBtgg) · [Short: Push Fix & Installer](https://youtube.com/shorts/NRVV_QhZZv8) · [Short: 5 Day-1 CN-ROM Fixes](https://youtube.com/shorts/tLrDKexFx5k) · [Short: Circle to Search](https://youtube.com/shorts/cxkwH4roEmM)
> - **Telegram Release Channel (English):** [@reroute_app](https://t.me/reroute_app)

---

## Live Walkthrough & Screenshots (Vivo X300 Ultra · CN OriginOS 7 / Android 17)

<p align="center">
  <img src="docs/media/reroute_demo.gif" alt="Reroute live UI walkthrough on Vivo X300 Ultra (OriginOS 7)" width="280" />
</p>

| Home & Hardware Gestures | OriginOS Detection & Privacy |
| :---: | :---: |
| ![Home Dashboard & Gestures](docs/screenshots/reroute_01_home_gestures.png) | ![System & Transparent Permissions](docs/screenshots/reroute_02_system_privacy.png) |
| **Offline AI Studio & CN-ROM Tools** | **Style Studio & Release Notes** |
| ![Tools & Device Utilities](docs/screenshots/reroute_03_tools_ai.png) | ![Style Studio & Built-In Guide](docs/screenshots/reroute_04_studio_notes.png) |

---

## Features

### Hardware Button & Gesture Remapping
- **0.5 s Power Button Hold:** Intercepts the stock Chinese assistant (Jovi / BlueLM / Breeno) and launches **Google Gemini**, **Gemini with Microphone**, **Gemini Live**, **ChatGPT Voice**, **Perplexity**, **Claude**, **MUSE / active default Android AI assistant** (even from lock screen), or any installed app — with millisecond timing presets if your ROM flashes a brief overlay.
- **Double-Hold Power:** Opens the standard Android power / restart menu without losing your remapped single hold.
- **Double-Press Power:** Remaps the OEM Wallet shortcut to **Circle to Search / Screen Search**, **Screen Translate**, **Flashlight**, **Screenshot**, **Split Screen**, or any app.
- **120 Hz Smooth Infinite Home Screens (OriginOS):** Seamless live finger-following wrap between the last and first Home screen (keeps live dock and status bar intact, zero rubber-band bounce).
- **Extra Triggers:** Back-tap (accelerometer detector with live calibration), Bottom Navigation Bar hold (automatically hides behind keyboards and fullscreen video/games), Side Edge Volume slider/shortcut, Volume-key combos, Quick Settings tiles, and a Home Screen widget.

### Offline Custom Wake Word
- Optional 100% on-device wake word engine powered by **ONNX Runtime** (`Silero VAD` + `openWakeWord`).
- Train `"Hey Reroute"` or any custom phrase locally with multi-take enrollment, far-field gain control, hard-negative rejection, and a zero-drain smart window policy.
- Also supports intercepting screen-off stock voice wakeup (`Hi Jovi` / `Xiao V`) into your chosen assistant.

### Push Notifications & Background Permissions Unlocker
- Audits every installed app's **Doze exemption**, **Standby Bucket**, **background network policy**, **`POST_NOTIFICATIONS`**, **Google FCM** status, and OEM **Autostart / Associated Startup**.
- Apply exemptions in one tap via **Shizuku** (you pick the exact actions and review the summary first), or export an exact **ADB script** to run from a PC. Includes safe rollback.

### Live Home Screen Icon Badges
- Renders crisp numeric unread counters (`1`, `5`, `99+`) or icon-matched colored dots directly over stock OriginOS and ColorOS home screen icons — including WhatsApp, Signal, Discord, Gmail, and **cloned/dual apps**.
- Tracks home-screen page swipes, respects folders and dock rows, and optionally mutes noisy stock SMS badges.

### OriginOS / ColorOS System Utilities
- **Native Multi-Audio (Simultaneous Sound):** Enable Android `AudioService` Multi-Audio Focus in 1 tap via Shizuku (or ADB) so music keeps playing alongside Camera video recording, Telegram voice notes, games, and navigation on Android 11–17 (plus per-app AppOps for Android 11–14).
- **Anti-Brick Safe Debloater:** Disable unused CN preloads with built-in browser/keyboard/launcher safeguards and one-tap rollback.
- **Private DNS (DoT) & Quick Settings Tile:** One-tap presets for Cloudflare (`1.1.1.1`), Quad9, AdGuard, Google DNS, or custom hostnames.
- **A-GPS & GNSS Monitor:** Configure SUPL/NTP servers and inspect live satellite lock status.
- **Charging Monitor:** Real-time USB/battery wattage, voltage, current, charging efficiency, thermal readings, and session curve.
- **ServiceGuard:** Watches the Accessibility gesture service and alerts you once if OEM battery management disables it.
- **CN-to-EN Firmware Glossary:** Searchable dictionary mapping Chinese OriginOS/ColorOS menu strings to plain English.
- **Super Pocket Cards:** Attach custom apps to OriginOS swipe-up pocket cards.
- **Caffeine & Mobile Network Quick Settings Tiles.**

### On-Device AI Photo Tools, Installer & Style Studio (Full Build)
- **Offline AI Photo Eraser:** Remove objects or passers-by locally via ONNX Runtime (`LaMa`, `SlimSAM`, `YOLOX`, optional local diffusion refinement, and privacy blur).
- **3× Photo Detail Upscaler:** Enhance small images completely offline.
- **Reroute Installer:** Default APK / XAPK / APKS / APKM package handler with `apksig` signature verification, tap-to-copy signer SHA-256 fingerprint, target SDK preview, 1-tap Shizuku installs, Android 14+ update ownership, and ColorOS/OriginOS fallback support.
- **Offline Voice Recorder:** Local audio recording and notes.
- **Style Studio:** Aurora/Lumi/Anime icon packs, Glass Home widgets, and custom `.ttf` UI font previews.

---

## Privacy & Zero Telemetry

Reroute is designed to stay strictly on your device:
- **Zero analytics, zero crash-reporting servers, zero tracking SDKs, zero accounts, and zero device identifiers.**
- All gesture settings, notification badge counts, wake word embeddings, and local crash diagnostics stay in private on-device storage.
- **Network access (`INTERNET`) is used only for:**
  1. Checking **GitHub Releases** (`github.com/lkeen553A/reroute/releases/latest/download/update-*.json`, with automatic `api.github.com/repos/lkeen553A/reroute/releases/latest` fallback, at most once per 24h) for app updates — only when update checks are enabled (disabled entirely in the F-Droid build), and APKs download only when you explicitly tap Update. No device IDs, cookies, or tracking parameters are ever sent.
  2. Downloading optional on-device AI model files (if you explicitly tap download inside AI Photo Studio or Wake Word).
  3. Opening the optional DonationAlerts webpage in your browser if you tap the support button.

---

## Permissions Explained

Every permission in `AndroidManifest.xml` maps directly to a user-facing feature. Reroute does **not** request `QUERY_ALL_PACKAGES` (it uses scoped `<queries>` declarations instead).

| Permission / Service | Why it is needed | Optional? |
| --- | --- | --- |
| **Accessibility Service** (`BIND_ACCESSIBILITY_SERVICE`) | Detects the stock OEM assistant/wallet overlay so Reroute can dismiss it and launch your chosen assistant or gesture, tracks launcher grids for live icon badges, and automates Autostart toggles when requested. Never logs passwords or transmits screen content. | Core for remapping & badges |
| **Display over other apps** (`SYSTEM_ALERT_WINDOW`) | Draws the optional Bottom Bar trigger, Edge Volume gesture, live icon badge overlay, and allows launching assistants reliably from the lock screen. | Optional |
| **Notification Listener** (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Counts active unread notifications locally to draw live home-screen icon badges. Notification content never leaves your phone. | Only for Icon Badges |
| **Microphone** (`RECORD_AUDIO` / `FOREGROUND_SERVICE_MICROPHONE`) | Used only if you enable the offline custom Wake Word engine or open Voice Recorder. | Only for Wake Word / Recorder |
| **Install / Delete Packages** (`REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `REQUEST_DELETE_PACKAGES`) | Powers the built-in `.apk`/`.xapk`/`.apks` Reroute Installer and self-updates from GitHub Releases. | Only for Installer / Updates |
| **Location** (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_LOCATION_EXTRA_COMMANDS`) | Used strictly by the GNSS / A-GPS satellite monitor tool and A-GPS assistance data refresh. | Only for A-GPS Monitor |
| **System Settings** (`WRITE_SETTINGS`, `WRITE_SECURE_SETTINGS`, `Shizuku`) | Optional (granted via Shizuku or ADB) for toggling Private DNS, granting background push exemptions, safe debloating, and voice-interaction service handoff. | Optional |
| **Foreground Services & Boot** (`FOREGROUND_SERVICE_*`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `POST_NOTIFICATIONS`) | Keeps the optional keep-alive shield, wake word listener, and model downloads running reliably across reboots on aggressive Chinese ROMs. | Optional |

---

## Keeping Reroute Alive on OriginOS

Chinese OriginOS builds aggressively suspend background services and Accessibility helpers unless exempted. After installing Reroute:

1. **Allow Restricted Settings (Android 13+):** Open **Settings → Apps → Reroute → three-dot menu (⋮) → Allow restricted settings**, then enable **Reroute · Gesture Service** in **Settings → Accessibility**.
2. **Autostart & Associated Startup:** Open **iManager → App management → Autostart** (or **App Info → Permissions → Autostart**) and enable **Autostart** and **Associated startup** for both **Reroute** and **Google**.
3. **High Background Power Usage:** Open **App Info → Battery → Background power usage** and select **High background power usage** (unrestricted) for **Reroute** and **Google**.
4. **Lock in Recents:** Open Recent Apps, swipe down (or tap the card menu) on **Reroute**, and tap **Lock** so "Clear all" does not kill the service.
5. **Lock-Screen Pop-ups (for power-button assistant on lock screen):** In App Info for **Reroute** and **Google**, enable **Display pop-up windows while running in the background** and **Show on lock screen**.

---

## Builds: Lite vs Full

Both APKs share the same `dev.reroute.app` package ID and RSA-4096 signing certificate (`b4:4f:8a:84:20:85:24:f4:b9:72:e7:b3:89:bb:fe:a0:f1:d6:6b:5e:e0:a1:c5:fd:2c:51:ee:84:c6:f2:24:7f`), so you can switch between them anytime without losing settings:

| Build | Size | ABI | What's Included | VirusTotal |
| --- | --- | --- | --- | --- |
| **Reroute Lite** | **~703 KB** | Universal | Power/gesture remapping, Circle to Search, Push & Background Unlocker, Live Icon Badges, Private DNS, A-GPS, Safe Debloater, Charging Monitor, Glossary, Reroute Installer, Style Studio (no ONNX native libs) | [0/65 Clean](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection) |
| **Reroute Full** | **13.4 MB** | `arm64-v8a` | Everything in Lite **+** embedded ONNX Runtime for Offline Custom Wake Word (`Silero VAD` + `openWakeWord`) and Offline AI Photo Studio (`LaMa` eraser, `SlimSAM`, `YOLOX`, 3× upscaler) | [67/68 Clean](https://www.virustotal.com/gui/file/2b6c5869bff5377509b5df8ae2ac4759a6966466ef278b2a3521c1f981958577) |

---

## Compatibility

- **Vivo / iQOO** running **OriginOS 4, 5, 6, 7** (Android 11–17) — CN and Global builds.
- **OPPO / OnePlus / Realme** running **ColorOS** (Android 11–17).
- Requires **Android 11+ (API 30+)**; Full build includes ARM64 (`arm64-v8a`) ONNX Runtime native libraries.

---

## Building from Source

### Linux / macOS / Windows (Gradle — FOSS Lite & F-Droid)

`Reroute Lite` builds cleanly with standard Gradle using only FOSS Maven Central and Google Maven dependencies (`shizuku`, `hiddenapibypass`, `apksig`) — zero prebuilt `.jar`/`.so` blobs required:

```bash
# F-Droid edition (pure FOSS Lite, in-app self-updater disabled — updates via F-Droid)
./gradlew :app:assembleFdroidRelease

# Standalone Lite edition (with optional opt-in GitHub Releases check)
./gradlew :app:assembleLiteRelease
```

### Windows (Full + Lite via Android SDK Build-Tools)

Reroute Full (with optional ARM64 ONNX Runtime) and Lite also build directly with Android SDK Build-Tools (`aapt2`, `d8`/`r8`, `zipalign`, `apksigner`) and JDK 11+ via [`build_apk.ps1`](build_apk.ps1):

1. Create a local `signing.properties` (ignored by Git) pointing to your keystore, or pass `-AllowDebugSign` for local testing.
2. Run:
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .\build_apk.ps1 -SkipInstall
   ```

---

## Optional Support

Reroute is completely free, MIT open-source, and has zero ads, paywalls, or telemetry. Happy New Year 2027! Building and maintaining it takes a lot of time and resources — and my ChatGPT subscription is running out. If Reroute saves you time on your phone and you'd like to chip in toward renewing it (or leave a ★ Star on GitHub), I would be genuinely grateful (always 100% optional):

- **Card / DonationAlerts:** [donationalerts.com/r/reroute_app](https://www.donationalerts.com/r/reroute_app)
- **Crypto (Direct — 1-tap copy on [project page](https://lkeen553a.github.io/reroute/#support)):**

| Network / Asset | Public Address |
| --- | --- |
| **Bitcoin (`BTC`)** | `bc1qeqyw29ljvvkc7cucydxglwdcn27v6rhks3pznh` |
| **USDT (`TRC20` / TRON)** | `TM7vZ856JMaCBxnAKo95BtXf5tDnVVapeF` |
| **TON (`TON` / USDT-TON)** | `UQAwqdt5W8oy3FT-A-domLM_t9jLWZ8bL4k-goU96YN9jkjw` |
| **Ethereum / BNB Smart Chain / EVM (`ETH`, `BNB`, `USDT`, `USDC`)** | `0x9460531c2f00EDFc2B2E7efe623c418a981799Cc` |
| **Solana (`SOL` / `USDC`)** | `FZixYHQiufosx13FZCY2tSxuLZhUYByXBEkRL2j4bAfb` |

---

*Unofficial project, not affiliated with Vivo, iQOO, OPPO, OnePlus, Realme, or Google.*
