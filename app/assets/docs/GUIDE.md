# Start

## Quick start
<!-- guide:first -->
1. Install **Google** and **Google Gemini** (or **ChatGPT** / **Perplexity**) from Google Play.
2. Enable **Reroute · Gesture Service** in Android Settings → Accessibility.
3. On OriginOS, enable **Autostart**, **High background power usage**, and **Lock in recents** for both Reroute and Google.
4. Set your power-button hold action in Reroute and hold the power button for 0.5 seconds to verify.

> Reroute works without root, collects zero telemetry, and keeps every setting locally on your device.

## Manual setup
<!-- guide:manual -->
### Enable the Gesture Service
1. Open Android Settings → Accessibility → Downloaded apps → **Reroute · Gesture Service**.
2. If Android blocks the switch with "Restricted setting", open App Info for Reroute, tap the top-right three-dot menu, and tap **Allow restricted settings**.
3. Return to Accessibility and enable the service.

### Lock Reroute in memory (OriginOS)
- Open **iManager → App management → Autostart** and turn on Reroute.
- Open **App Info → Battery → Background power usage** and select **High background power usage**.
- Open Recents, pull down (or tap the menu) on the Reroute card, and tap **Lock**.

## Optional Shizuku setup
<!-- guide:shizuku -->
Shizuku lets Reroute grant `WRITE_SECURE_SETTINGS`, fix delayed push notifications, toggle Private DNS, and restore disabled system packages without a PC cable.
1. Install and start **Shizuku** using Android Wireless Debugging.
2. Open **System → Privacy & permissions → Choose Shizuku actions** inside Reroute.
3. Pick only the actions you want and confirm the summary before anything is applied.

## Voice wake word & assistant launch
<!-- guide:voice -->
Reroute supports launching Google Gemini, ChatGPT Voice, Perplexity, or any app from the power button, plus an optional 100% on-device wake word engine powered by ONNX Runtime (`Silero VAD` + `openWakeWord`).
- Choose **Gemini with microphone** for instant voice listening, or **Gemini Live** for hands-free conversation.
- If the built-in Chinese assistant (Jovi / BlueLM / Breeno) still flashes, check that Reroute's gesture service is running and keep the stock power-button assistant toggle enabled so Reroute can intercept it cleanly.

## Permissions & privacy
<!-- guide:permissions -->
Every permission in Reroute is optional and directly tied to a visible feature.
- **AccessibilityService**: intercepts OEM assistant/wallet triggers to remap the power button and draw optional overlays.
- **Display over other apps**: required for the bottom navigation bar trigger, edge volume slider, and lock-screen assistant launch.
- **Notification Listener**: only needed if you turn on **Icon badges**. Notification text never leaves your phone.

# Features

## Power button & double press
<!-- guide:power -->
- **Long-press power (0.5 s)**: launch Google Gemini, Gemini Live, ChatGPT Voice, Perplexity, or any app.
- **Double hold power**: opens the standard Android power / restart menu.
- **Double-press power**: remap the OEM Wallet shortcut to **Circle to Search / Screen Search**, **Screen Translate**, **Flashlight**, **Screenshot**, **Split Screen**, or any installed app.

## Screen search & gestures
<!-- guide:gestures -->
Trigger **Circle to Search / Screen Search** in three ways without root:
- Double-press the power button.
- Double-tap the back of your phone (accelerometer-based detector with live calibration).
- Long-press the bottom navigation bar pill (automatically hides behind keyboards and fullscreen video/games).

## Home screen & edge gestures
<!-- guide:home-gestures -->
- **Infinite home loop**: wrap seamlessly between the first and last home screen pages without fighting launcher animation.
- **Edge volume gesture**: swipe up or down along the screen edge to adjust media volume or fire a side button shortcut.
- **Hide navigation pill** & **Home long-press**: customize bottom bar visibility and hold actions cleanly.
- **Cloned app label**: set an exact home-screen label override for dual/cloned apps so unread badges attach accurately.

## Push & notification unlocker
<!-- guide:push -->
Chinese ROMs aggressively freeze background apps via Doze, PEM, and Athena.
- Open **System → Push & Permissions** to audit every installed app's Doze exemption, background network policy, Autostart, and FCM status.
- Apply selected exemptions in one tap via Shizuku, or export an exact ADB script to run from a PC.

## Live icon badges
<!-- guide:badges -->
Render crisp numeric unread counters (`1`, `5`, `99+`) or dots directly on top of stock OriginOS and ColorOS home screen icons — including WhatsApp, Signal, Discord, Gmail, and cloned apps.
- On OriginOS, badges glide smoothly with page swipes and respect folders and dock icons.
- You can optionally hide noisy stock SMS badges while keeping Reroute's custom counters active.

## Offline AI photo tools & Style studio
<!-- guide:photo -->
- **AI Eraser Studio**: remove unwanted objects or passers-by 100% locally with ONNX Runtime (`LaMa`, `SlimSAM`, `YOLOX`, and optional `Realistic Vision 5.1`).
- **3× Photo Detail Upscaler**: enhance small images completely offline using bundled ONNX super-resolution.
- **Style Studio**: customize Aurora, Lumi, and Anime icon packs, Glass Home widgets, and custom `.ttf` UI fonts.

## System tools & diagnostics
<!-- guide:tools -->
- **Charging Monitor**: live wattage, voltage, current, efficiency, and session charging curve.
- **Private DNS & A-GPS**: one-tap DoT presets (Cloudflare, Quad9, AdGuard, Google) and Quick Settings tiles.
- **Safe Debloater**: selectively disable unused CN bloatware with anti-brick safeguards and full rollback.
- **Reroute Installer**: inspect permissions and signatures before installing `.apk`, `.xapk`, or `.apks` bundles.

## Updates via GitHub Releases
<!-- guide:updates -->
Reroute checks only GitHub Releases when you enable update checks. There is no tracking server, no installation ID, and APK downloads only start when you explicitly tap Update.

# Help

## Icon badges not updating
<!-- guide:missing-badges -->
1. Verify **Notification access** is enabled for Reroute in Android Settings.
2. Verify **Reroute · Gesture Service** is active in Accessibility so overlays can track the home screen.
3. For cloned apps (dual messenger), keep one unread notification in the shade and long-press the app row in **Icon badges** to assign its exact icon label.

## ColorOS double press turns off the screen
<!-- guide:wallet -->
On ColorOS / OPPO / OnePlus / Realme devices, double-press interception relies on the built-in Wallet / Quick Pay shortcut.
- Open **Double-press power button** settings in Reroute and make sure the system Wallet shortcut is enabled.
- If the OEM Wallet component was previously disabled, restore it via Shizuku inside the Wallet recovery prompt.

## Assistant or lock-screen overlay issues
<!-- guide:jovi -->
If Jovi / BlueLM / Breeno still interrupts or the assistant does not open on the lock screen:
1. Grant **Display over other apps** to both Reroute and Google.
2. In OriginOS App Info for Google and Reroute, enable **Display pop-up windows while running in the background** and **Show on lock screen**.
3. If a brief white border or overlay appears during power-button hold, adjust milliseconds in **Gestures → Assistant timing**.

## Power button white frame or delay
<!-- guide:power-window -->
On some Android 15–17 builds, a brief translucent or white frame can flash when intercepting the stock power-button assistant.
- Open **Gestures → Assistant timing** and test the **Fast** preset or fine-tune the settle delay in milliseconds.

## Delayed notifications
<!-- guide:late -->
If messages arrive only after opening an app:
1. Open **Push & Permissions** in Reroute, select your messengers, and apply Doze + Background + Autostart exemptions.
2. Confirm **Google Basic Services** is turned on in OriginOS Settings → Accounts / Google.

## Service turns off after reboot
<!-- guide:connection -->
1. Enable **Autostart** and **High background power usage** for Reroute.
2. Lock Reroute in the Recents switcher.
3. Enable **ServiceGuard** in **System → Background activity** to get an instant silent reminder if the ROM disables Accessibility.
