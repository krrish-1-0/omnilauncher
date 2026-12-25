package com.omnilauncher.app.core.backup

import com.omnilauncher.app.data.prefs.LauncherSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreValidationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun acceptsValidEntryNamesOnly() {
        assertTrue(BackupRestoreManager.validateEntryName("backup.json"))
        assertTrue(BackupRestoreManager.validateEntryName("icons/custom_123.png"))
        assertTrue(BackupRestoreManager.validateEntryName("icons/APP_ICON.PNG"))
    }

    @Test
    fun rejectsZipTraversalAndUnexpectedPaths() {
        assertFalse(BackupRestoreManager.validateEntryName("../backup.json"))
        assertFalse(BackupRestoreManager.validateEntryName("icons/../../evil.png"))
        assertFalse(BackupRestoreManager.validateEntryName("icons\\windows.png"))
        assertFalse(BackupRestoreManager.validateEntryName("/etc/passwd"))
        assertFalse(BackupRestoreManager.validateEntryName("icons/sub/nested.png"))
        assertFalse(BackupRestoreManager.validateEntryName("icons/not_a_png.jpg"))
        assertFalse(BackupRestoreManager.validateEntryName("arbitrary.txt"))
    }

    @Test
    fun validatesSupportedSchemaVersions() {
        assertFalse(BackupRestoreManager.validateSchemaVersion(0))
        assertTrue(BackupRestoreManager.validateSchemaVersion(1))
        assertTrue(BackupRestoreManager.validateSchemaVersion(2))
        assertFalse(BackupRestoreManager.validateSchemaVersion(3))
        assertFalse(BackupRestoreManager.validateSchemaVersion(99))
    }

    @Test
    fun validatesPngMagicHeader() {
        val validPng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00
        )
        val invalidBytes = "not a png".toByteArray()
        assertTrue(BackupRestoreManager.hasPngHeader(validPng))
        assertFalse(BackupRestoreManager.hasPngHeader(invalidBytes))
        assertFalse(BackupRestoreManager.hasPngHeader(byteArrayOf()))
    }

    @Test
    fun restoresV5SettingsPayloadAndRoundTripsV6Fields() {
        val legacyV5Json = """{"gridColumns":5,"gridRows":6,"homePageCount":3,"darkThemeMode":"DARK"}"""
        val decodedLegacy = json.decodeFromString<LauncherSettings>(legacyV5Json)
        assertEquals(5, decodedLegacy.gridColumns)
        assertEquals(3, decodedLegacy.homePageCount)
        assertTrue(decodedLegacy.showFocusPage)
        assertTrue(decodedLegacy.favoriteThemeIds.isEmpty())

        val v6Settings = LauncherSettings(
            homePageCount = 4,
            showFocusPage = false,
            favoriteThemeIds = listOf("aurora_glass", "minimal_obsidian")
        )
        val encoded = json.encodeToString(v6Settings)
        val roundTripped = json.decodeFromString<LauncherSettings>(encoded)
        assertEquals(4, roundTripped.homePageCount)
        assertFalse(roundTripped.showFocusPage)
        assertEquals(listOf("aurora_glass", "minimal_obsidian"), roundTripped.favoriteThemeIds)
    }
}
