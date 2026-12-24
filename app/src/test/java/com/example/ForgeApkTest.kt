package com.example

import com.example.data.ForgeConfig
import com.example.data.ForgeProjectGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ForgeApkTest {

    @Test
    fun `default config matches ForgeAPK Studio readme exactly`() {
        val cfg = ForgeConfig()
        assertEquals("com.forgeapk.webapp-v1.0.0-debug-apk", cfg.artifactName)
        assertEquals("com.forgeapk.webapp-v1.0.0-android-apk-project.zip", cfg.zipFileName)
        assertEquals(
            "keytool -genkey -v -keystore release.jks -alias release-key -keyalg RSA -keysize 2048 -validity 9125 -dname \"O=ForgeAPK Builder\"",
            cfg.keytoolCommand
        )
        val readme = ForgeProjectGenerator.generateReadme(cfg)
        assertTrue(readme.contains("# My Web App (com.forgeapk.webapp)"))
        assertTrue(readme.contains("Generated with **ForgeAPK Studio**."))
        assertTrue(readme.contains("Build Android APK -> Run workflow"))
        assertTrue(readme.contains("com.forgeapk.webapp-v1.0.0-debug-apk"))
    }

    @Test
    fun `validation rejects bad package names and urls`() {
        assertNotNull(ForgeProjectGenerator.validate(ForgeConfig(packageName = "BadName")))
        assertNotNull(ForgeProjectGenerator.validate(ForgeConfig(targetUrl = "ftp://bad")))
        assertNotNull(ForgeProjectGenerator.validate(ForgeConfig(appName = "")))
        assertNull(ForgeProjectGenerator.validate(ForgeConfig()))
    }

    @Test
    fun `zip builder outputs complete android project and matching workflow artifact`() {
        val cfg = ForgeConfig(
            appName = "My Web App",
            packageName = "com.forgeapk.webapp",
            versionName = "1.0.0",
            targetUrl = "https://example.com",
            permCamera = true
        )
        val zipBytes = ForgeProjectGenerator.buildZipBytes(cfg)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                e = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("README.md"))
        assertTrue(entries.containsKey(".github/workflows/build-apk.yml"))
        assertTrue(entries.containsKey("app/build.gradle.kts"))
        assertTrue(entries.containsKey("app/src/main/java/com/forgeapk/webapp/MainActivity.kt"))
        assertTrue(entries.getValue(".github/workflows/build-apk.yml").contains("com.forgeapk.webapp-v1.0.0-debug-apk"))
        assertTrue(entries.getValue("app/src/main/AndroidManifest.xml").contains("android.permission.CAMERA"))
        val rootGradle = entries.getValue("build.gradle.kts")
        assertTrue(rootGradle.contains("version \"9.3.1\""))
        assertTrue(rootGradle.contains("kotlin-gradle-plugin:2.3.21"))
        val appGradle = entries.getValue("app/build.gradle.kts")
        assertTrue(appGradle.contains("compileSdk = 36"))
        assertTrue(appGradle.contains("androidx.drawerlayout:drawerlayout:1.1.1"))
        assertTrue(appGradle.contains("androidx.customview:customview:1.1.0"))
        assertTrue(!appGradle.contains("org.jetbrains.kotlin.android"))
        assertTrue(!appGradle.contains("kotlinOptions"))
    }

    @Test
    fun `custom folder routes index html and MainActivity java cleanly without duplicate kt`() {
        val cfg = ForgeConfig(
            appName = "My Local App",
            packageName = "com.forgeapk.webapp",
            targetUrl = "",
            useCustomFolder = true,
            customFolderName = "MySite",
            customFiles = listOf(
                com.example.data.CustomUserFile("index.html", "<h1>Hello</h1>".toByteArray()),
                com.example.data.CustomUserFile("css/style.css", "body{}".toByteArray()),
                com.example.data.CustomUserFile("img/logo.png", byteArrayOf(1, 2, 3, 4), isBinary = true),
                com.example.data.CustomUserFile("MainActivity.java", "class MainActivity {}".toByteArray())
            )
        )
        assertNull(ForgeProjectGenerator.validate(cfg))
        val zipBytes = ForgeProjectGenerator.buildZipBytes(cfg)
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = zis.readBytes()
                e = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("app/src/main/assets/index.html"))
        assertTrue(entries.containsKey("app/src/main/assets/css/style.css"))
        assertTrue(entries.containsKey("app/src/main/assets/img/logo.png"))
        assertTrue(entries.containsKey("app/src/main/java/com/forgeapk/webapp/MainActivity.java"))
        assertTrue(!entries.containsKey("app/src/main/java/com/forgeapk/webapp/MainActivity.kt"))
    }

    @Test
    fun `custom folder with only index html auto loads local asset in generated MainActivity`() {
        val cfg = ForgeConfig(
            useCustomFolder = true,
            targetUrl = "",
            customFolderName = "OfflineHtml",
            customFiles = listOf(
                com.example.data.CustomUserFile("index.html", "<h1>Offline</h1>".toByteArray())
            )
        )
        assertNull(ForgeProjectGenerator.validate(cfg))
        val files = ForgeProjectGenerator.generateFiles(cfg)
        val kt = files.first { it.path.endsWith("MainActivity.kt") }.content
        assertTrue(kt.contains("file:///android_asset/index.html"))
        assertTrue(kt.contains("allowFileAccess = true"))
    }
}
