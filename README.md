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
- Safe maintenance shortcuts to Android's app manager, battery saver, battery-optimization and storage settings
- User-confirmed cleanup of this app's own temporary cache only
- Indicative root-presence checks (not proof of root access)
- Read-only scan for empty directories inside a user-selected Storage Access Framework folder, with a 5,000-directory safety cap; no automatic deletion
- On-demand audit of launchable installed apps, showing app label, package ID, version and system/user classification, with a shortcut to Android's app-info page
- Optional seven-day foreground-usage report for visible launcher apps, gated by the user's explicit Usage Access setting; usage data is read locally and is not uploaded
- On-demand audit of dangerous permissions declared by visible launcher apps, showing grant status and a shortcut to each app's Android settings; no permission is changed automatically
- Local comparison of successive sensitive-permission audits, highlighting newly requested permissions and grant/revoke state changes; the baseline and latest comparison are stored only in the app's private preferences
- Explainable app-review panel combining visible-app metadata, granted/denied dangerous-permission counts and optional seven-day foreground usage; its 0–100 attention indicator is a review-priority aid, not a security score or malware verdict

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

The installed-app audit queries launcher activities visible to the app and reports their labels, package IDs and version names; it does not request QUERY_ALL_PACKAGES and is not a complete inventory of every installed package. The app-review indicator adds 12 points per granted dangerous permission and 8 points when the version name is unavailable, capped at 100; it is deliberately not a malware classifier. Foreground usage is contextual only and does not affect the indicator. Missing Usage Access or missing history is shown as unknown rather than treated as zero. The optional usage report requires the user to enable Android's special Usage Access setting. It reports foreground time only, not battery or CPU consumption, and is limited to visible launcher apps and whatever history Android provides. Usage data is processed locally and is not uploaded by this feature. The sensitive-permission audit reads only package permission metadata for visible launcher apps; it does not read protected personal content and never grants or revokes permissions. A declared or granted sensitive permission is not, by itself, evidence of malware. The permission-change history compares successive manual scans on the same installation. A permission missing from a later scan is marked as no longer visible/requested, not proof that it was revoked, because Android package visibility can vary. This local history is removed if the app's data is cleared and is not uploaded. The current app does not modify system files, uninstall apps automatically, or perform privileged repairs. The maintenance panel opens Android settings so the user can manage apps, battery and storage. Cache cleanup is limited to this app's own temporary cache and requires confirmation. Root detection is heuristic and cannot prove that root access is available. Android's sandbox blocks access to protected system data; the app reports only information exposed through permitted Android APIs. No ADB/Shizuku or root operation is active in this version. RAM boosters cannot safely force-release other apps' memory and software cannot directly cool a CPU; the app explains these limits rather than claiming fake repairs.

## License

No license has been selected. Reuse rights should not be assumed until a license is added.
