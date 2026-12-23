package com.example.data

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ForgeConfig(
    val appName: String = "My Web App",
    val packageName: String = "com.forgeapk.webapp",
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val targetUrl: String = "https://example.com",
    val signingOrg: String = "ForgeAPK Builder",
    val enableJavaScript: Boolean = true,
    val enableZoomControls: Boolean = true,
    val allowCleartextHttp: Boolean = false,
    val includeGithubWorkflow: Boolean = true,
    val permCamera: Boolean = false,
    val permRecordAudio: Boolean = false,
    val permVibrate: Boolean = false
) {
    val safeVersion: String
        get() = versionName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "").ifEmpty { "1.0.0" }

    val safePackage: String
        get() = packageName.trim().lowercase(Locale.US)

    val zipFileName: String
        get() = "$safePackage-v$safeVersion-android-apk-project.zip"

    val artifactName: String
        get() = "$safePackage-v$safeVersion-debug-apk"

    val keytoolCommand: String
        get() {
            val safeOrg = signingOrg.trim().ifBlank { "ForgeAPK Builder" }
                .replace("\"", "")
                .replace("\\", "")
            return "keytool -genkey -v -keystore release.jks -alias release-key -keyalg RSA -keysize 2048 -validity 9125 -dname \"O=$safeOrg\""
        }
}

data class ForgeProjectFile(
    val path: String,
    val content: String
)

data class SavedForgeZip(
    val fileName: String,
    val internalPath: String,
    val visibleLocation: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

object ForgeProjectGenerator {

    private val PACKAGE_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")

    fun validate(config: ForgeConfig): String? {
        val name = config.appName.trim()
        if (name.isEmpty()) return "Enter an App Name."
        if (name.length > 30) return "App Name must be 30 characters or fewer."
        if (!PACKAGE_REGEX.matches(config.packageName.trim())) {
            return "Package ID must be lowercase reverse-DNS (e.g. com.forgeapk.webapp)."
        }
        if (config.versionName.trim().isEmpty()) return "Enter a Version Name (e.g. 1.0.0)."
        val url = config.targetUrl.trim()
        if (url.isEmpty() || (!url.startsWith("https://") && !url.startsWith("http://"))) {
            return "Enter a valid URL starting with https:// or http://."
        }
        return null
    }

    fun generateReadme(config: ForgeConfig): String {
        val appName = config.appName.trim().ifEmpty { "My Web App" }
        val pkg = config.packageName.trim().ifEmpty { "com.forgeapk.webapp" }
        return """
# $appName ($pkg)

Generated with **ForgeAPK Studio**.

## Option 1: Build APK automatically in the cloud (GitHub Actions)
1. Extract this ZIP and upload all files to a GitHub repository.
2. Open the **Actions** tab on GitHub and click **Build Android APK -> Run workflow**.
3. Once finished (about 2 minutes), download **${config.artifactName}** to get your installable `.apk` file.

## Option 2: Build locally with Android Studio or Terminal
1. Open this folder in **Android Studio** (or install JDK 17 + Android SDK).
2. Run `gradle assembleDebug` (or **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** in Android Studio).
3. Your APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Release Signing Command
```bash
${config.keytoolCommand}
```
        """.trimIndent()
    }

    fun generateFiles(config: ForgeConfig): List<ForgeProjectFile> {
        val pkg = config.packageName.trim()
        val pkgPath = pkg.replace('.', '/')
        val appName = config.appName.trim().ifEmpty { "My Web App" }
        val safeRootName = appName.replace("\"", "").replace("\\", "").ifBlank { "MyWebApp" }
        val escapedAppName = appName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
        val safeUrl = config.targetUrl.trim().replace("\"", "\\\"")

        val perms = buildString {
            appendLine("    <uses-permission android:name=\"android.permission.INTERNET\" />")
            appendLine("    <uses-permission android:name=\"android.permission.ACCESS_NETWORK_STATE\" />")
            if (config.permCamera) {
                appendLine("    <uses-permission android:name=\"android.permission.CAMERA\" />")
            }
            if (config.permRecordAudio) {
                appendLine("    <uses-permission android:name=\"android.permission.RECORD_AUDIO\" />")
            }
            if (config.permVibrate) {
                appendLine("    <uses-permission android:name=\"android.permission.VIBRATE\" />")
            }
        }
        val cleartextAttr = if (config.allowCleartextHttp) {
            "\n        android:usesCleartextTraffic=\"true\""
        } else {
            ""
        }

        val files = mutableListOf(
            ForgeProjectFile(
                path = "README.md",
                content = generateReadme(config)
            ),
            ForgeProjectFile(
                path = "settings.gradle.kts",
                content = """
                    pluginManagement {
                        repositories {
                            google()
                            mavenCentral()
                            gradlePluginPortal()
                        }
                    }
                    dependencyResolutionManagement {
                        repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                        repositories {
                            google()
                            mavenCentral()
                        }
                    }
                    rootProject.name = "$safeRootName"
                    include(":app")
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "build.gradle.kts",
                content = """
                    plugins {
                        id("com.android.application") version "8.7.3" apply false
                        id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                    }
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "gradle.properties",
                content = """
                    org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
                    android.useAndroidX=true
                    kotlin.code.style=official
                    android.nonTransitiveRClass=true
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = ".gitignore",
                content = """
                    *.iml
                    .gradle
                    /local.properties
                    /.idea
                    /build
                    /app/build
                    debug.keystore
                    release.jks
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "app/build.gradle.kts",
                content = """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                    }

                    android {
                        namespace = "$pkg"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "$pkg"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = ${config.versionCode.coerceAtLeast(1)}
                            versionName = "${config.safeVersion}"
                        }

                        buildTypes {
                            release {
                                isMinifyEnabled = false
                                proguardFiles(
                                    getDefaultProguardFile("proguard-android-optimize.txt"),
                                    "proguard-rules.pro"
                                )
                            }
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }

                        kotlinOptions {
                            jvmTarget = "17"
                        }
                    }

                    dependencies {
                        implementation("androidx.core:core-ktx:1.15.0")
                        implementation("androidx.activity:activity-ktx:1.9.3")
                    }
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "app/proguard-rules.pro",
                content = "# ProGuard / R8 keep rules for $pkg\n"
            ),
            ForgeProjectFile(
                path = "app/src/main/AndroidManifest.xml",
                content = """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

$perms
    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"$cleartextAttr
        android:theme="@style/Theme.App">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|keyboardHidden">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "app/src/main/res/values/strings.xml",
                content = """
                    <resources>
                        <string name="app_name">$escapedAppName</string>
                    </resources>
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "app/src/main/res/values/themes.xml",
                content = """
                    <resources>
                        <style name="Theme.App" parent="android:Theme.Material.NoActionBar">
                            <item name="android:statusBarColor">#0B1220</item>
                            <item name="android:navigationBarColor">#0B1220</item>
                            <item name="android:windowBackground">#0B1220</item>
                        </style>
                    </resources>
                """.trimIndent()
            ),
            ForgeProjectFile(
                path = "app/src/main/java/$pkgPath/MainActivity.kt",
                content = """
package $pkg

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this).apply {
            settings.javaScriptEnabled = ${config.enableJavaScript}
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = ${config.enableZoomControls}
            settings.displayZoomControls = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("$safeUrl")
        }

        setContentView(webView)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
                """.trimIndent()
            )
        )

        if (config.includeGithubWorkflow) {
            files.add(
                ForgeProjectFile(
                    path = ".github/workflows/build-apk.yml",
                    content = """
name: Build Android APK

on:
  workflow_dispatch:
  push:
    branches: [ main, master ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Set up Android SDK
        uses: android-actions/setup-android@v3

      - name: Accept Android SDK licenses
        run: yes | sdkmanager --licenses >/dev/null || true

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.10.2'

      - name: Assemble Debug APK
        run: gradle :app:assembleDebug --no-daemon

      - name: Upload APK artifact
        uses: actions/upload-artifact@v4
        with:
          name: ${config.artifactName}
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
                    """.trimIndent()
                )
            )
        }

        return files
    }

    fun buildZipBytes(config: ForgeConfig): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            generateFiles(config).forEach { file ->
                zip.putNextEntry(ZipEntry(file.path))
                zip.write(file.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
