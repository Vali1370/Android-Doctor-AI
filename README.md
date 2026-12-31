# Android Doctor AI

An Android device health and diagnostics app with transparent permission levels: Standard, ADB/Shizuku (planned), and Root (planned).

## Current status
**Early foundation (v0.1.0):** safe, read-only diagnostics without root. Advanced ADB/Shizuku and root integrations are planned, not enabled.

## Included checks
- Device model, manufacturer, Android version and SDK level
- Battery percentage, charging state and OS-reported health
- Internal storage capacity and free space
- System-available RAM snapshot
- Sensors exposed by Android
- Clear limits on what an ordinary app can inspect

## Build
Open in Android Studio, sync Gradle and run the `app` configuration. To build locally, run `gradle assembleDebug`. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds a debug APK on pushes and pull requests to `main`, and uploads it as a workflow artifact.

## Safety and privacy
All current checks are read-only. The app does not modify system files, uninstall apps or run automatic repairs. Android's sandbox blocks access to protected system data; only information exposed through Android APIs is reported. No ADB/Shizuku or root operation is active in this version.

## License
No license has been selected. Reuse rights should not be assumed until a license is added.
