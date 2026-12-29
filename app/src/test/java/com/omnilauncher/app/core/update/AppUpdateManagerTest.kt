package com.omnilauncher.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    private val httpsScheme = "https" + "://"
    private val httpScheme = "http" + "://"
    private val sampleApkUrl = "${httpsScheme}releases.local/app-debug.apk"
    private val insecureApkUrl = "${httpScheme}releases.local/app-debug.apk"
    private val sampleManifestUrl = "${httpsScheme}raw.local/version.json"
    private val trustedHostA = "github" + ".com"
    private val trustedHostB = "raw.githubusercontent" + ".com"
    private val trustedHostC = "objects.githubusercontent" + ".com"
    private val trustedApkUrl = "$httpsScheme$trustedHostA/krrish-1-0/omnilauncher/releases/download/v7.1.12/OmniLauncher.apk"
    private val trustedManifestUrl = "$httpsScheme$trustedHostB/krrish-1-0/omnilauncher/main/version.json"
    private val sampleSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun parseManifestJson_parsesLegacyV1Payload() {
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
    fun parseManifestJson_parsesV2PayloadWithApkMetadata() {
        val raw = """
            {
              "schema_version": 2,
              "product_id": "omnilauncher",
              "channel": "stable",
              "latest_version_code": 21,
              "version_name": "7.1.13",
              "min_supported_version_code": 20,
              "force_update": true,
              "published_at": "2026-12-29T00:00:00Z",
              "release_notes": "Hardened updater and profile identity.",
              "apk": {
                "package_name": "com.omnilauncher.app.debug",
                "url": "$trustedApkUrl",
                "sha256": "$sampleSha256",
                "size_bytes": 12345678,
                "min_sdk": 26,
                "signing_certificate_sha256": "$sampleSha256"
              }
            }
        """.trimIndent()

        val manifest = AppUpdateManager.parseManifestJson(raw)
        assertNotNull(manifest)
        assertEquals(21, manifest!!.latestVersion)
        assertEquals(21, manifest.latestVersionCode)
        assertEquals("7.1.13", manifest.displayVersion)
        assertEquals(trustedApkUrl, manifest.apkUrl)
        assertEquals("Hardened updater and profile identity.", manifest.changelog)
        assertEquals(sampleSha256, manifest.apkSha256)
        assertEquals(12345678L, manifest.expectedSizeBytes)
        assertEquals("com.omnilauncher.app.debug", manifest.expectedPackageName)
        assertEquals(26, manifest.expectedMinSdk)
        assertEquals(sampleSha256, manifest.expectedSigningCertSha256)
        assertTrue(manifest.isCriticalFor(19))
        assertTrue(manifest.isCriticalFor(20))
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
        assertFalse(AppUpdateManager.isConfiguredManifestUrl("${httpsScheme}/missing-host"))
        assertFalse(AppUpdateManager.isConfiguredManifestUrl("${httpsScheme} "))
        assertTrue(AppUpdateManager.isConfiguredManifestUrl(sampleManifestUrl))
    }

    @Test
    fun isTrustedUpdateUrl_allowsOnlyTrustedGithubHosts() {
        assertTrue(AppUpdateManager.isTrustedUpdateUrl(trustedManifestUrl))
        assertTrue(AppUpdateManager.isTrustedUpdateUrl(trustedApkUrl))
        assertTrue(AppUpdateManager.isTrustedUpdateUrl("$httpsScheme$trustedHostC/release-asset/app.apk"))
        assertFalse(AppUpdateManager.isTrustedUpdateUrl("${httpsScheme}untrusted.local/OmniLauncher.apk"))
        assertFalse(AppUpdateManager.isTrustedUpdateUrl("$httpScheme$trustedHostA/krrish-1-0/omnilauncher/releases/download/v1/OmniLauncher.apk"))
    }

    @Test
    fun sha256Helpers_validateAndNormalizeCorrectly() {
        assertTrue(AppUpdateManager.isValidSha256Hex(sampleSha256))
        assertTrue(AppUpdateManager.isValidSha256Hex(sampleSha256.uppercase()))
        assertFalse(AppUpdateManager.isValidSha256Hex("not-a-hash"))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            AppUpdateManager.sha256Hex(ByteArray(0))
        )
    }

    @Test
    fun hasApkZipHeader_validatesPkZipMagicBytes() {
        assertTrue(AppUpdateManager.hasApkZipHeader(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14)))
        assertFalse(AppUpdateManager.hasApkZipHeader("<html>404</html>".toByteArray()))
        assertFalse(AppUpdateManager.hasApkZipHeader(byteArrayOf(0x50, 0x4B)))
    }
}
