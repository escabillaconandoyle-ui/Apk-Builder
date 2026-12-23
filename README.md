# Gemma GGUF (`com.aistudio.gemmagguf.vqmzrk`)

Android tuning workbench and GGUF download manager for Gemma 4 E2B.

## Option 1: Build APK automatically in the cloud (GitHub Actions)
1. Push this app to a GitHub repository (or extract the ZIP and upload all files).
2. Open the **Actions** tab on GitHub and click **Build Android APK -> Run workflow** (it also runs automatically on push to `main` / `master`).
3. Once finished, download **Gemma-GGUF-v1.0-debug-apk** to get your installable `.apk` file.

## Option 2: Build locally with Android Studio or Terminal
1. Open this folder in **Android Studio** (JDK 17 + Android SDK).
2. Run `./gradlew :app:assembleDebug` (or **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** in Android Studio).
3. Your APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
