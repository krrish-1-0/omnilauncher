package com.omnilauncher.app.themeengine

import androidx.compose.ui.graphics.Color
import com.omnilauncher.app.core.util.Contrast
import com.omnilauncher.app.data.prefs.LauncherSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastAndThemeResolverTest {

    @Test
    fun wcagContrastMeetsMinimumsForOnColorAndEnsureContrast() {
        val onWhite = Contrast.onColor(Color.White)
        val onBlack = Contrast.onColor(Color.Black)
        assertTrue(Contrast.ratio(onWhite, Color.White) >= Contrast.MIN_TEXT_RATIO)
        assertTrue(Contrast.ratio(onBlack, Color.Black) >= Contrast.MIN_TEXT_RATIO)

        val lowContrastBg = Color(0xFF141820)
        val adjusted = Contrast.ensureContrast(
            accent = Color(0xFF1E2430),
            surface = lowContrastBg,
            minRatio = Contrast.MIN_TEXT_RATIO
        )
        assertTrue(Contrast.ratio(adjusted, lowContrastBg) >= Contrast.MIN_TEXT_RATIO)
    }

    @Test
    fun interfaceModeIsIndependentFromThemeArtworkDarkness() {
        val darkThemePack = ThemePackConfig.default()
        val lightModeSettings = LauncherSettings(darkThemeMode = "LIGHT")
        val darkModeSettings = LauncherSettings(darkThemeMode = "DARK")
        val systemModeSettings = LauncherSettings(darkThemeMode = "SYSTEM")

        val lightResolved = ThemeResolver.resolve(
            themeConfig = darkThemePack,
            settings = lightModeSettings,
            palette = null,
            systemDark = true
        )
        assertFalse(lightResolved.tokens.colors.isDark)

        val darkResolved = ThemeResolver.resolve(
            themeConfig = darkThemePack,
            settings = darkModeSettings,
            palette = null,
            systemDark = false
        )
        assertTrue(darkResolved.tokens.colors.isDark)

        val systemLightResolved = ThemeResolver.resolve(
            themeConfig = darkThemePack,
            settings = systemModeSettings,
            palette = null,
            systemDark = false
        )
        assertFalse(systemLightResolved.tokens.colors.isDark)
    }

    @Test
    fun reducedMotionAndBatterySaverRestrictLiveBackgroundAndBlur() {
        val theme = ThemePackConfig.default()
        val reduced = ThemeResolver.resolve(
            themeConfig = theme,
            settings = LauncherSettings(reducedMotionEnabled = true, performanceMode = "BALANCED"),
            palette = null,
            systemDark = true
        )
        assertTrue(reduced.reducedMotion)
        assertFalse(reduced.tokens.liveBackgroundAllowed)
        assertFalse(reduced.tokens.motion.allowPressScale)

        val eco = ThemeResolver.resolve(
            themeConfig = theme,
            settings = LauncherSettings(reducedMotionEnabled = false, performanceMode = "ECO"),
            palette = null,
            systemDark = true
        )
        assertFalse(eco.tokens.useBlur)
        assertFalse(eco.tokens.liveBackgroundAllowed)
    }

    @Test
    fun tonalColorSystemMatchesSlateTealSpecAndWcagForAllPresets() {
        val slateTeal = TonalColorSystem.generate(Color(0xFFA8E6CF), isDark = true)
        assertTrue(slateTeal.surface == Color(0xFF0E1315))
        assertTrue(slateTeal.low == Color(0xFF141B1E))
        assertTrue(slateTeal.container == Color(0xFF1B2428))
        assertTrue(slateTeal.high == Color(0xFF232E33))
        assertTrue(slateTeal.primary == Color(0xFFA8E6CF))
        assertTrue(slateTeal.onPrimary == Color(0xFF0A261D))
        assertTrue(slateTeal.textHigh == Color(0xFFE6EEEC))
        assertTrue(slateTeal.textMuted == Color(0xFF9AA8A5))

        for (preset in TonalColorSystem.PRESETS) {
            val dark = TonalColorSystem.generate(preset.color, isDark = true)
            assertTrue(Contrast.ratio(dark.primary, dark.container) >= Contrast.MIN_TEXT_RATIO)
            assertTrue(Contrast.ratio(dark.onPrimary, dark.primary) >= Contrast.MIN_TEXT_RATIO)

            val light = TonalColorSystem.generate(preset.color, isDark = false)
            assertTrue(Contrast.ratio(light.primary, light.container) >= Contrast.MIN_TEXT_RATIO)
            assertTrue(Contrast.ratio(light.onPrimary, light.primary) >= Contrast.MIN_TEXT_RATIO)
        }
    }
}
