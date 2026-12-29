package com.omnilauncher.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsMappingTest {

    @Test
    fun normalizesLegacyPerformanceModesHonestly() {
        assertEquals("HIGH_REFRESH", LauncherPreferences.normalizePerformanceMode("PRO_120HZ"))
        assertEquals("HIGH_REFRESH", LauncherPreferences.normalizePerformanceMode("HIGH_REFRESH"))
        assertEquals("ECO", LauncherPreferences.normalizePerformanceMode("ECO_30HZ"))
        assertEquals("ECO", LauncherPreferences.normalizePerformanceMode("ECO"))
        assertEquals("BALANCED", LauncherPreferences.normalizePerformanceMode("BALANCED"))
        assertEquals("BALANCED", LauncherPreferences.normalizePerformanceMode("unknown"))
    }

    @Test
    fun performanceModeLabelsAreHonestAndFreeOfRefreshRateClaims() {
        assertEquals("Battery saver", LauncherPreferences.performanceModeLabel("ECO"))
        assertEquals("Battery saver", LauncherPreferences.performanceModeLabel("ECO_30HZ"))
        assertEquals("Balanced", LauncherPreferences.performanceModeLabel("BALANCED"))
        assertEquals("High motion", LauncherPreferences.performanceModeLabel("HIGH_REFRESH"))
        assertEquals("High motion", LauncherPreferences.performanceModeLabel("PRO_120HZ"))
    }

    @Test
    fun normalizesEdgeWheelSides() {
        assertEquals("LEFT", LauncherPreferences.normalizeEdgeWheelSide("left"))
        assertEquals("OFF", LauncherPreferences.normalizeEdgeWheelSide("OFF"))
        assertEquals("RIGHT", LauncherPreferences.normalizeEdgeWheelSide("RIGHT"))
        assertEquals("RIGHT", LauncherPreferences.normalizeEdgeWheelSide("invalid"))
    }

    @Test
    fun migratesLegacyReflectionSwipeDownToSupportedAction() {
        assertEquals("SEARCH", LauncherPreferences.normalizeSwipeDownAction("NOTIFICATIONS"))
        assertEquals("CONTROLS", LauncherPreferences.normalizeSwipeDownAction("CONTROLS"))
        assertEquals("FLASHLIGHT", LauncherPreferences.normalizeSwipeDownAction("FLASHLIGHT"))
        assertEquals("NONE", LauncherPreferences.normalizeSwipeDownAction("NONE"))
    }

    @Test
    fun v6SettingsHaveSafeDefaults() {
        val defaults = LauncherSettings()
        assertTrue(defaults.showFocusPage)
        assertTrue(defaults.favoriteThemeIds.isEmpty())
    }

    @Test
    fun perPageHomeLayoutModesNormalizeAndRoundTrip() {
        val defaults = LauncherSettings()
        assertFalse(defaults.showHomeAddButton)
        assertEquals(LauncherPreferences.PAGE_MODE_CLASSIC, defaults.layoutModeForPage(0))

        val encoded = LauncherPreferences.encodePageLayoutModes(
            mapOf(
                0 to "CLASSIC",
                1 to "ALL_APPS",
                2 to "FOLDERS",
                3 to "SMART_CATEGORIES",
                4 to "PHONE_CATEGORIES"
            )
        )
        val decoded = LauncherPreferences.decodePageLayoutModes(encoded)
        assertEquals(LauncherPreferences.PAGE_MODE_ALL_APPS, decoded[1])
        assertEquals(LauncherPreferences.PAGE_MODE_FOLDERS, decoded[2])
        assertEquals(LauncherPreferences.PAGE_MODE_SMART_CATEGORIES, decoded[3])
        assertEquals(LauncherPreferences.PAGE_MODE_PHONE_CATEGORIES, decoded[4])
    }

    @Test
    fun wallpaperAnimationModesNormalizeSafely() {
        assertEquals("OFF", LauncherPreferences.normalizeWallpaperAnimationMode("static"))
        assertEquals("COSMIC_STARDUST", LauncherPreferences.normalizeWallpaperAnimationMode("stardust"))
        assertEquals("FLOATING_EMBERS", LauncherPreferences.normalizeWallpaperAnimationMode("embers"))
        assertEquals("AURORA_BREATH", LauncherPreferences.normalizeWallpaperAnimationMode("aurora"))
        assertEquals("SUBTLE_PULSE", LauncherPreferences.normalizeWallpaperAnimationMode("breath"))
        assertEquals("CINEMA_KEN_BURNS", LauncherPreferences.normalizeWallpaperAnimationMode("unknown"))
    }
}
