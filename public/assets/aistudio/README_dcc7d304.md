# My Web App (com.forgeapk.webapp)

Generated with **ForgeAPK Studio**.

## Option 1: Build APK automatically in the cloud (GitHub Actions)
1. Extract this ZIP and upload all files to a GitHub repository.
2. Open the **Actions** tab on GitHub and click **Build Android APK -> Run workflow**.
3. Once finished (about 2 minutes), download **com.forgeapk.webapp-v1.0.0-debug-apk** to get your installable `.apk` file.

## Option 2: Build locally with Android Studio or Terminal
1. Open this folder in **Android Studio** (or install JDK 17 + Android SDK).
2. Run `gradle assembleDebug` (or **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** in Android Studio).
3. Your APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Release Signing Command
```bash
keytool -genkey -v -keystore release.jks -alias release-key -keyalg RSA -keysize 2048 -validity 9125 -dname "O=ForgeAPK Builder"
```
