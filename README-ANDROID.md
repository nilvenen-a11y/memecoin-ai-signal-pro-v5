# Memecoin AI Signal Pro — Android companion app

This is a native Kotlin + Jetpack Compose Android client for the read-only signal API in the backend project.

## Build APK

Open this directory in Android Studio (recent version with Android SDK 35), sync Gradle, then run:
```bash
gradle :android:app:assembleDebug
```
APK output:
`android/app/build/outputs/apk/debug/app-debug.apk`

A GitHub Actions workflow is included. Push the project to GitHub, then open **Actions → Build Android APK → Run workflow**. The workflow builds the debug APK and uploads it as an artifact named `memecoin-ai-signal-pro-debug-apk` (available for 14 days). You can also download it from the completed workflow run under **Artifacts**.

The workflow uses Java 17 and Gradle 8.9. Open the repository root (the folder containing `settings.gradle.kts`) if building locally.

## Connect

1. Deploy the backend and its read-only API behind HTTPS.
2. Set `SIGNAL_API_TOKEN` on the server.
3. In the app Settings, enter the HTTPS base URL and the same bearer token.
4. Tap Connect. The app refreshes every 30 seconds.

The token is held in app memory only; it is not persisted to disk. Use a unique, high-entropy token. Never use HTTP for a public deployment.

## Safety

The Android app only performs GET requests to read-only signal endpoints. It has no order, wallet, account, or position execution UI or client methods.
