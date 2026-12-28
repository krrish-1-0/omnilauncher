package com.omnilauncher.app.themeengine

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.core.util.Contrast
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.OmniColorTokens
import com.omnilauncher.app.ui.design.tokens.OmniColorPalette
import com.omnilauncher.app.ui.design.tokens.OmniMotionTokens
import com.omnilauncher.app.ui.design.tokens.OmniTokens
import com.omnilauncher.app.ui.design.tokens.OmniTypographyTokens

@Immutable
data class ResolvedTheme(
    val isDark: Boolean,
    val tokens: OmniTokens,
    val legacyColorTokens: OmniColorTokens,
    val materialColorScheme: ColorScheme,
    val reducedMotion: Boolean,
    val useBlur: Boolean,
    val liveBackgroundAllowed: Boolean
)

/**
 * Pure, unit-testable resolver for One Omni v6.
 *
 * Editorial Luxury Palette ("Obsidian Titanium" Dark & "Alabaster Paper" Light):
 * - Zero cold blue/navy cast on surfaces; uses true neutral obsidian, warm stone,
 *   champagne titanium, and architectural alabaster paper.
 * - [LauncherSettings.darkThemeMode] (DARK / LIGHT / SYSTEM) is authoritative for chrome,
 *   surfaces, and text — theme artwork [ThemePackConfig.isDark] never overrides interface mode.
 * - Accent and onAccent are contrast-checked via WCAG 2.1 [Contrast].
 * - Top and bottom wallpaper veils adapt to [WallpaperLuminance] for guaranteed legibility.
 */
object ThemeResolver {

    fun resolveIsDark(darkThemeMode: String, systemDark: Boolean): Boolean =
        when (darkThemeMode.uppercase()) {
            "LIGHT" -> false
            "SYSTEM" -> systemDark
            else -> true
        }

    fun resolve(
        themeConfig: ThemePackConfig,
        settings: LauncherSettings,
        palette: WallpaperLuminance?,
        systemDark: Boolean,
        dynamicPrimaryOverride: Color? = null,
        dynamicSecondaryOverride: Color? = null
    ): ResolvedTheme {
        val isDark = resolveIsDark(settings.darkThemeMode, systemDark)
        val reducedMotion = settings.reducedMotionEnabled
        val isBatterySaver = settings.performanceMode.equals("ECO", ignoreCase = true) ||
            settings.performanceMode.equals("ECO_30HZ", ignoreCase = true)

        val blurIntensity = settings.blurIntensity.coerceIn(0f, 1f)
        val useBlur = blurIntensity > 0.05f && !isBatterySaver && !reducedMotion
        val blurRadius = (10f + blurIntensity * 16f).dp
        val liveBackgroundAllowed = settings.liveWallpaperBgEnabled && !reducedMotion && !isBatterySaver

        val customAccentHex = TonalColorSystem.normalizeHex(settings.accentColorHex)
        val seedColor = when {
            dynamicPrimaryOverride != null -> dynamicPrimaryOverride
            customAccentHex.isNotEmpty() -> parseHexColor(customAccentHex, Color(0xFFA8E6CF))
            else -> themeConfig.colors.primaryAccentColor
        }
        val tonal = TonalColorSystem.generate(seedColor = seedColor, isDark = isDark)

        // Material 3 Tonal Dark & Adaptive Harmony surface ramp (defaults to Deep Slate-Teal):
        // Surface #0E1315 -> Low #141B1E -> Container #1B2428 -> High #232E33
        val canvas = tonal.surface
        val canvasElevated = tonal.low
        val surfaceSolid = tonal.container
        val surfaceRaised = tonal.high

        val glassAlpha = if (blurIntensity <= 0.05f) {
            1.0f
        } else {
            val baseGlass = if (isDark) 0.78f else 0.82f
            (baseGlass + (1f - blurIntensity) * 0.14f).coerceIn(0.72f, 0.96f)
        }
        val glassStrongAlpha = if (blurIntensity <= 0.05f) {
            1.0f
        } else {
            (glassAlpha + 0.12f).coerceIn(0.86f, 0.98f)
        }

        val surfaceGlass = surfaceSolid.copy(alpha = glassAlpha)
        val surfaceGlassStrong = canvasElevated.copy(alpha = glassStrongAlpha)

        val accent = tonal.primary
        val accentSecondary = dynamicSecondaryOverride?.let {
            Contrast.ensureContrast(it, surfaceSolid, Contrast.MIN_LARGE_TEXT_OR_UI_RATIO)
        } ?: tonal.secondary
        val onAccent = tonal.onPrimary

        val lum = palette ?: WallpaperLuminance.fromFallbackColor(themeConfig.colors.backgroundColor)
        val veilTopAlpha: Float
        val veilBottomAlpha: Float
        val veilBaseColor: Color
        val directText: Color
        val directShadow: Color

        if (isDark) {
            veilBaseColor = canvas
            veilTopAlpha = (0.30f + lum.topLuminance * 0.34f).coerceIn(0.28f, 0.68f)
            veilBottomAlpha = (0.42f + lum.bottomLuminance * 0.34f).coerceIn(0.40f, 0.78f)
            directText = tonal.textHigh
            directShadow = Color(0xCC000000)
        } else {
            if (lum.isTopBright) {
                veilBaseColor = canvas
                veilTopAlpha = (0.38f + (1f - lum.topLuminance) * 0.25f).coerceIn(0.35f, 0.68f)
                veilBottomAlpha = (0.50f + (1f - lum.bottomLuminance) * 0.24f).coerceIn(0.50f, 0.76f)
                directText = tonal.textHigh
                directShadow = Color(0x66FFFFFF)
            } else {
                veilBaseColor = Color(0xFF0E1315)
                veilTopAlpha = (0.36f + lum.topLuminance * 0.28f).coerceIn(0.35f, 0.64f)
                veilBottomAlpha = (0.50f + lum.bottomLuminance * 0.24f).coerceIn(0.50f, 0.74f)
                directText = Color(0xFFE6EEEC)
                directShadow = Color(0xB3000000)
            }
        }

        val textPrimary = tonal.textHigh
        val textSecondary = tonal.textMuted
        val textTertiary = tonal.textTertiary
        val outlineSubtle = if (isDark) textPrimary.copy(alpha = 0.12f) else textPrimary.copy(alpha = 0.11f)
        val divider = if (isDark) textPrimary.copy(alpha = 0.08f) else textPrimary.copy(alpha = 0.07f)
        val success = if (isDark) Color(0xFF81DFB2) else Color(0xFF1E7E52)
        val warning = if (isDark) Color(0xFFE8C178) else Color(0xFF9C5D00)
        val error = if (isDark) Color(0xFFEB7A7E) else Color(0xFFB83232)
        val info = accent
        val focusRing = Contrast.ensureContrast(accent, surfaceSolid, Contrast.MIN_LARGE_TEXT_OR_UI_RATIO)
        val scrim = if (isDark) Color(0xA6070B0C) else Color(0x6610181A)
        val surfaceSelected = accent.copy(alpha = if (isDark) 0.18f else 0.12f)

        val colorPalette = OmniColorPalette(
            isDark = isDark,
            canvas = canvas,
            canvasElevated = canvasElevated,
            surfaceGlass = surfaceGlass,
            surfaceGlassStrong = surfaceGlassStrong,
            surfaceSolid = surfaceSolid,
            surfaceRaised = surfaceRaised,
            surfaceSelected = surfaceSelected,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textTertiary = textTertiary,
            outlineSubtle = outlineSubtle,
            divider = divider,
            accent = accent,
            accentSecondary = accentSecondary,
            onAccent = onAccent,
            success = success,
            warning = warning,
            error = error,
            info = info,
            focusRing = focusRing,
            scrim = scrim,
            veilTop = veilBaseColor.copy(alpha = veilTopAlpha),
            veilBottom = veilBaseColor.copy(alpha = veilBottomAlpha),
            directWallpaperText = directText,
            directWallpaperShadow = directShadow
        )

        val typography = OmniTypographyTokens.scaled(settings.fontScale)
        val motion = OmniMotionTokens(reducedMotion = reducedMotion)

        val tokens = OmniTokens(
            colors = colorPalette,
            typography = typography,
            motion = motion,
            useBlur = useBlur,
            blurRadius = blurRadius,
            liveBackgroundAllowed = liveBackgroundAllowed
        )

        val legacyColorTokens = OmniColorTokens(
            isDark = isDark,
            background = canvas,
            surface = surfaceSolid,
            surfaceElevated = surfaceRaised,
            surfaceSelected = surfaceSelected,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textTertiary = textTertiary,
            accentPrimary = accent,
            accentSecondary = accentSecondary,
            success = success,
            warning = warning,
            error = error,
            info = info,
            outline = outlineSubtle,
            divider = divider,
            focusRing = focusRing,
            scrim = scrim
        )

        val materialScheme = if (isDark) {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                secondary = accentSecondary,
                background = canvas,
                onBackground = textPrimary,
                surface = surfaceSolid,
                onSurface = textPrimary,
                surfaceVariant = surfaceRaised,
                onSurfaceVariant = textSecondary,
                outline = outlineSubtle,
                error = error
            )
        } else {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                secondary = accentSecondary,
                background = canvas,
                onBackground = textPrimary,
                surface = surfaceSolid,
                onSurface = textPrimary,
                surfaceVariant = surfaceRaised,
                onSurfaceVariant = textSecondary,
                outline = outlineSubtle,
                error = error
            )
        }

        return ResolvedTheme(
            isDark = isDark,
            tokens = tokens,
            legacyColorTokens = legacyColorTokens,
            materialColorScheme = materialScheme,
            reducedMotion = reducedMotion,
            useBlur = useBlur,
            liveBackgroundAllowed = liveBackgroundAllowed
        )
    }
}
