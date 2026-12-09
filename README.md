# HydraTrack — Android Studio project

A starter capstone application for hydration reminders and daily water-intake tracking.

## Included
- Kotlin + Jetpack Compose blue-and-white dashboard
- Add 150 ml, 250 ml, or 500 ml to today's intake
- Locally saved daily total and configurable daily goal
- Enable/disable hourly background reminders using WorkManager
- Android 13+ notification permission request

## Open in Android Studio
1. Extract the ZIP file.
2. Open Android Studio and choose **Open**.
3. Select the extracted `HydraTrack` folder (the folder containing `settings.gradle.kts`).
4. Allow Gradle sync to finish. Android Studio may download the required Gradle and Android dependencies.
5. Connect an Android phone with USB debugging enabled, or use an emulator.
6. Press **Run** to install the app.

## Build an APK
In Android Studio, choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
The debug APK is normally created at:
`app/build/outputs/apk/debug/app-debug.apk`

## Notification behavior and testing
- Grant notification permission when Android asks.
- Open HydraTrack and switch on **Hourly reminders**.
- WorkManager schedules recurring work with a one-hour interval. Android controls the exact execution time, so Doze mode, battery optimization, and manufacturer-specific background limits can delay delivery. This is not an exact-to-the-minute alarm.
- For a quick test, temporarily change the interval in `ReminderScheduler.kt` to 15 minutes (WorkManager's minimum periodic interval), build and test, then restore the one-hour interval.
- Confirm notifications are enabled for HydraTrack in Android Settings > Apps > HydraTrack > Notifications.
- Some phones have extra battery/background restrictions; check the phone manufacturer's settings if reminders are delayed.

## Current prototype limitations — address before final capstone deployment
- The intake total is stored locally and does not yet automatically reset at midnight.
- No calendar/history screen, user accounts, cloud backup, or professional evaluation module yet.
- The daily goal is configurable and should be selected based on your capstone's approved requirements; the app does not provide medical hydration advice.
- Add a proper app icon, branding, testing, and privacy information before release.

Package name: `com.example.hydratrack`
Minimum Android version: Android 8.0 (API 26)
Target SDK: 35

## Optional: publish a GitHub Release like the Quench example

This project includes `.github/workflows/release-apk.yml`.

1. Create a GitHub repository and upload the contents of this project.
2. In GitHub, open **Releases** and choose **Draft a new release**.
3. Create a tag such as `v1.0` and publish the release.
4. The workflow builds `app-debug.apk` and attaches it to that GitHub Release.
5. You can also run the workflow manually from **Actions**; the APK will be available as a workflow artifact.

The workflow creates a debug APK for testing, not a production-signed release. Do not publish it as a final production app without configuring release signing and completing testing.
