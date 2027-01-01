# Android Doctor AI

A privacy-conscious Android device diagnostics app with transparent access levels and safe, read-only hardware checks.

## Current status

**Early foundation (v0.1.0):** the current app runs in the standard Android app sandbox without root. ADB/Shizuku and root integrations are planned and are not active yet.

## Included diagnostics

- Device manufacturer, model, Android version, SDK level and build identifier
- Battery percentage, charging state, OS-reported health and temperature
- Internal storage capacity, available space and usage percentage
- System RAM snapshot and low-memory warning state
- Estimated CPU usage from `/proc/stat` when readable, processor ABI and thermal status
- Sensor inventory and selected live sensor readings
- Network transport and Android-reported internet validation status, with live network change updates
- GPS provider enabled/disabled state only; no coordinates or location history are collected
- Bluetooth adapter enabled/disabled state; no nearby-device scan or pairing is performed
- User-triggered display, vibration, speaker, microphone, camera and flashlight checks

Hardware checks are limited to what Android exposes to an ordinary application. A successful API check is not a guarantee that a component is fully healthy; physical testing on the target device is still required.

## Requirements

- Android 8.0 (API 26) or newer
- Android Studio with the project Gradle configuration, or the GitHub Actions debug APK artifact

## Install a debug APK

1. Open the repository's **Actions** tab.
2. Select a successful workflow run.
3. Download the `Android-Doctor-AI-debug` artifact and extract the APK.
4. Install it on an Android 8.0+ device. Android may ask you to allow installation from the app used to open the APK.

The debug APK is for testing and is not a signed production release.

## Build locally

Open the project in Android Studio, sync Gradle and run the `app` configuration. To build from a configured command line, run:

```bash
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Permissions and privacy

Permissions are requested only for the relevant user-triggered checks. Microphone samples are temporary and deleted after playback; camera preview is user-initiated; flashlight control does not record media. Bluetooth status on Android 12+ requests the Nearby devices permission when the user taps its check. The GPS check reads only whether the GPS provider is enabled and does not request location permission.

The current app is read-only with respect to system configuration. It does not modify system files, uninstall apps, or perform automatic repairs. Android's sandbox blocks access to protected system data; the app reports only information exposed through permitted Android APIs. No ADB/Shizuku or root operation is active in this version.

## License

No license has been selected. Reuse rights should not be assumed until a license is added.
