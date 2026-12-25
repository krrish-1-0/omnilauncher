package com.omnilauncher.app.ui.settings

import com.omnilauncher.app.data.prefs.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRegistrySearchTest {

    @Test
    fun blankQueryReturnsAllEntriesAndEveryRouteIsRegistered() {
        val all = SettingsRegistry.search("", LauncherSettings())
        assertTrue(all.size >= 12)
        assertTrue(all.all { it.route in SettingsRegistry.allRoutes })
    }

    @Test
    fun tokenPrefixSearchRanksTitleMatchesHighest() {
        val settings = LauncherSettings()
        val results = SettingsRegistry.search("theme", settings)
        assertTrue(results.isNotEmpty())
        assertEquals("appearance.themes", results.first().id)

        val motionResults = SettingsRegistry.search("reduced motion", settings)
        assertTrue(motionResults.isNotEmpty())
        assertEquals("accessibility.reduced_motion", motionResults.first().id)

        val focusPageResults = SettingsRegistry.search("focus page", settings)
        assertTrue(focusPageResults.any { it.id == "home.grid_and_pages" || it.id == "home.show_focus_page" })
    }

    @Test
    fun performanceStatusNeverUsesBannedRefreshClaims() {
        val settings = LauncherSettings(performanceMode = "HIGH_REFRESH")
        val perfEntry = SettingsRegistry.entries().first { it.id == "performance.mode" }
        val status = perfEntry.statusProvider(settings).orEmpty()
        assertEquals("High motion", status)
        assertTrue(!status.contains("Hz", ignoreCase = true))
        assertTrue(!status.contains("refresh", ignoreCase = true))
    }
}
