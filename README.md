# m-Use

**m-Use** is a low-power, high-precision Bluetooth HID wireless mouse and trackpad app for Android. It connects directly to Windows, macOS, Linux, ChromeOS, and iPadOS devices over the native Android Bluetooth HID Device Profile — no companion desktop software or drivers required.

## Highlights

- **Event-Driven Low-Power HID Engine**: Coalesces pointer motion into configurable polling profiles (**Ultra Eco** 45 Hz, **Balanced** 62 Hz, **Pro Burst** 125 Hz) and drops immediately to **0 packets/sec** at rest.
- **OLED Auto-Dim Sleep**: Dark obsidian OLED interface dims to near-black after inactivity and wakes instantaneously on touch.
- **Sub-Pixel Precision Tracking**: Preserves fractional sub-pixel movement residuals, suppresses capacitive finger-lift jitter, and supports three velocity acceleration curves (**Linear**, **Precision S**, **Adaptive Flick**).
- **Intuitive Controls**:
  - Multi-touch trackpad: 1-finger tap (Left click), 2-finger tap (Right click), 3-finger tap (Middle click), and 2-finger vertical/horizontal scrolling.
  - Dedicated vertical edge scroll rail (swaps sides in Left-Handed mode).
  - Tactile Left, Middle, and Right press-and-hold mouse buttons, plus **Back / Forward**, **Drag Lock**, and **Sniper Mode** (0.35× DPI precision).
- **Adaptive Layout**: Automatically switches between a bottom Navigation Bar on phones and a Navigation Rail on tablets and foldables.

## Zero-Driver Pairing

1. Open **m-Use** and switch to the **Devices** tab.
2. Grant Bluetooth permissions and tap **Make Discoverable**.
3. On your computer or tablet, open Bluetooth Settings and pair with your phone (**m-Use Mouse**).
4. Tap your paired host in **m-Use** to connect immediately.

## Requirements

- Android 9.0 (API 28) or higher with Bluetooth HID Device Profile support (minimum install SDK 24; devices without HID hardware fall back to local calibration preview).
- Least-privilege Bluetooth permissions (`BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`, and `BLUETOOTH_SCAN` with `neverForLocation` on Android 12+ — no location permission required).

## Building & Downloading the APK

### Automated GitHub Actions Builds
This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that automatically builds `m-Use-debug.apk`:
- Every push to `main`/`master` (or manual run in the **Actions** tab) uploads `m-Use-debug-apk` as a downloadable artifact.
- Pushing a version tag (e.g., `v1.0.0`) automatically publishes a GitHub Release with `m-Use-debug.apk` attached.

### Local Build
```bash
./gradlew :app:assembleDebug
```
The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
