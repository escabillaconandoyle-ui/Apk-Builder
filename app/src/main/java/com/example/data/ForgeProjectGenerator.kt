package com.example.data

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class CustomUserFile(
    val relativePath: String,
    val bytes: ByteArray,
    val isBinary: Boolean = false
) {
    val fileName: String
        get() = relativePath.substringAfterLast('/')

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CustomUserFile) return false
        return relativePath == other.relativePath &&
            isBinary == other.isBinary &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = relativePath.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + isBinary.hashCode()
        return result
    }
}

data class ForgeConfig(
    val appName: String = "My Web App",
    val packageName: String = "com.forgeapk.webapp",
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val targetUrl: String = "https://example.com",
    val useCustomFolder: Boolean = false,
    val customFolderName: String = "",
    val customFiles: List<CustomUserFile> = emptyList(),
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
    val content: String,
    val rawBytes: ByteArray? = null,
    val isBinary: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ForgeProjectFile) return false
        return path == other.path &&
            content == other.content &&
            isBinary == other.isBinary &&
            (rawBytes === other.rawBytes || (rawBytes != null && other.rawBytes != null && rawBytes.contentEquals(other.rawBytes)))
    }

    override fun hashCode(): Int {
        var result = path.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + (rawBytes?.contentHashCode() ?: 0)
        result = 31 * result + isBinary.hashCode()
        return result
    }
}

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
        if (config.useCustomFolder) {
            if (config.customFiles.isEmpty()) {
                return "Choose a folder containing your HTML or MainActivity files."
            }
        } else {
            val url = config.targetUrl.trim()
            if (url.isEmpty() || (!url.startsWith("https://") && !url.startsWith("http://"))) {
                return "Enter a valid URL starting with https:// or http://."
            }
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

## Option 2: Build offline in Code On The Go, Android Studio, or Terminal
1. Extract this ZIP and open the folder in **Code On The Go** (offline on your phone) or **Android Studio** (JDK 21 + Android SDK).
2. In **Code On The Go**, press **Sync**, then press **Play** (pre-configured for AGP 9.3.1, Gradle 9.6.1, compileSdk 36). Or run `gradle assembleDebug` in Terminal.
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
        val sanitizedCustom = if (config.useCustomFolder) {
            config.customFiles.mapNotNull { file ->
                sanitizeRelativePath(file.relativePath)?.let { safeRel -> file.copy(relativePath = safeRel) }
            }
        } else {
            emptyList()
        }
        val customJavaActivity = sanitizedCustom.firstOrNull { it.fileName == "MainActivity.java" }
        val customKotlinActivity = sanitizedCustom.firstOrNull { it.fileName == "MainActivity.kt" }
        val customAssets = sanitizedCustom.filter {
            it.fileName != "MainActivity.java" && it.fileName != "MainActivity.kt"
        }
        val entryHtml = customAssets.firstOrNull { it.relativePath.equals("index.html", ignoreCase = true) }
            ?: customAssets.firstOrNull { it.fileName.endsWith(".html", ignoreCase = true) || it.fileName.endsWith(".htm", ignoreCase = true) }

        val effectiveUrl = if (config.useCustomFolder && entryHtml != null) {
            "file:///android_asset/${entryHtml.relativePath}"
        } else {
            config.targetUrl.trim()
        }
        val safeUrl = effectiveUrl.replace("\"", "\\\"")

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
                    buildscript {
                        repositories {
                            google()
                            mavenCentral()
                        }
                        dependencies {
                            classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.21")
                        }
                    }

                    plugins {
                        id("com.android.application") version "9.3.1" apply false
                        id("com.android.library") version "9.3.1" apply false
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
                    }

                    android {
                        namespace = "$pkg"
                        compileSdk = 36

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
                    }

                    dependencies {
                        implementation("androidx.core:core-ktx:1.13.1")
                        implementation("androidx.appcompat:appcompat:1.7.0")
                        implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
                        implementation("androidx.webkit:webkit:1.12.1")
                        implementation("androidx.drawerlayout:drawerlayout:1.1.1")
                        implementation("androidx.customview:customview:1.1.0")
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
            )
        )

        when {
            customJavaActivity != null -> {
                files.add(
                    ForgeProjectFile(
                        path = "app/src/main/java/$pkgPath/MainActivity.java",
                        content = customJavaActivity.bytes.toString(Charsets.UTF_8)
                    )
                )
            }
            customKotlinActivity != null -> {
                files.add(
                    ForgeProjectFile(
                        path = "app/src/main/java/$pkgPath/MainActivity.kt",
                        content = customKotlinActivity.bytes.toString(Charsets.UTF_8)
                    )
                )
            }
            else -> {
                files.add(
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
            settings.allowFileAccess = ${config.useCustomFolder}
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
            }
        }

        customAssets.forEach { asset ->
            files.add(
                ForgeProjectFile(
                    path = "app/src/main/assets/${asset.relativePath}",
                    content = if (asset.isBinary) "" else asset.bytes.toString(Charsets.UTF_8),
                    rawBytes = if (asset.isBinary) asset.bytes else null,
                    isBinary = asset.isBinary
                )
            )
        }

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

      - name: Set up JDK 21
        uses: actions/setup-java@v5
        with:
          distribution: 'temurin'
          java-version: '21'

      - name: Accept Android SDK licenses
        run: |
          SDK_ROOT="${'$'}{ANDROID_HOME:-${'$'}{ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          SDKMANAGER="${'$'}(command -v sdkmanager || find "${'$'}SDK_ROOT/cmdline-tools" -name sdkmanager 2>/dev/null | head -n 1 || true)"
          if [ -n "${'$'}SDKMANAGER" ]; then
            yes | "${'$'}SDKMANAGER" --licenses >/dev/null || true
          fi

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '9.6.1'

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

    private fun sanitizeRelativePath(raw: String): String? {
        val cleaned = raw.trim().replace('\\', '/').trimStart('/')
        if (cleaned.isEmpty() || cleaned.contains("..")) return null
        val segments = cleaned.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty() || segments.any { it == "." || it == ".." }) return null
        return segments.joinToString("/")
    }

    fun buildZipBytes(config: ForgeConfig): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            generateFiles(config).forEach { file ->
                zip.putNextEntry(ZipEntry(file.path))
                zip.write(file.rawBytes ?: file.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
