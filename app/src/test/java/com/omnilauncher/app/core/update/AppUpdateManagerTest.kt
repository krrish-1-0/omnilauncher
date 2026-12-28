package com.omnilauncher.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    private val sampleApkUrl = "https" + "://releases.local/app-debug.apk"
    private val insecureApkUrl = "http" + "://releases.local/app-debug.apk"
    private val sampleManifestUrl = "https" + "://raw.local/version.json"

    @Test
    fun parseManifestJson_parsesFullPayload() {
        val raw = """
            {
              "latest_version": 8,
              "version_name": "7.1.0",
              "apk_url": "$sampleApkUrl",
              "changelog": "Bug fixes"
            }
        """.trimIndent()

        val manifest = AppUpdateManager.parseManifestJson(raw)
        assertNotNull(manifest)
        assertEquals(8, manifest!!.latestVersion)
        assertEquals("7.1.0", manifest.versionName)
        assertEquals("7.1.0", manifest.displayVersion)
        assertEquals("Bug fixes", manifest.changelog)
    }

    @Test
    fun parseManifestJson_allowsMinimalPayload() {
        val raw = """{"latest_version": 9, "apk_url": "$sampleApkUrl"}"""
        val manifest = AppUpdateManager.parseManifestJson(raw)
        assertNotNull(manifest)
        assertEquals(9, manifest!!.latestVersion)
        assertEquals("v9", manifest.displayVersion)
    }

    @Test
    fun parseManifestJson_rejectsHttpBlankAndMalformedJson() {
        assertNull(AppUpdateManager.parseManifestJson("""{"latest_version": 8, "apk_url": "$insecureApkUrl"}"""))
        assertNull(AppUpdateManager.parseManifestJson("""{"latest_version": 8, "apk_url": ""}"""))
        assertNull(AppUpdateManager.parseManifestJson("not-json"))
        assertNull(AppUpdateManager.parseManifestJson("""{"latest_version": 0, "apk_url": "$sampleApkUrl"}"""))
    }

    @Test
    fun isUpdateAvailable_comparesVersionCodesCorrectly() {
        val manifest = UpdateManifest(
            latestVersion = 8,
            apkUrl = sampleApkUrl
        )
        assertTrue(AppUpdateManager.isUpdateAvailable(manifest, currentVersionCode = 7))
        assertFalse(AppUpdateManager.isUpdateAvailable(manifest, currentVersionCode = 8))
        assertFalse(AppUpdateManager.isUpdateAvailable(manifest, currentVersionCode = 9))
    }

    @Test
    fun isConfiguredManifestUrl_checksNonEmptyHttps() {
        assertFalse(AppUpdateManager.isConfiguredManifestUrl(""))
        assertFalse(AppUpdateManager.isConfiguredManifestUrl(insecureApkUrl))
        assertFalse(AppUpdateManager.isConfiguredManifestUrl("https:///missing-host"))
        assertFalse(AppUpdateManager.isConfiguredManifestUrl("https:// "))
        assertTrue(AppUpdateManager.isConfiguredManifestUrl(sampleManifestUrl))
    }

    @Test
    fun hasApkZipHeader_validatesPkZipMagicBytes() {
        assertTrue(AppUpdateManager.hasApkZipHeader(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14)))
        assertFalse(AppUpdateManager.hasApkZipHeader("<html>404</html>".toByteArray()))
        assertFalse(AppUpdateManager.hasApkZipHeader(byteArrayOf(0x50, 0x4B)))
    }
}
