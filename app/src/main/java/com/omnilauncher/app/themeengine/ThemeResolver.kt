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

        val rawPrimary = dynamicPrimaryOverride ?: themeConfig.colors.primaryAccentColor
        val rawSecondary = dynamicSecondaryOverride ?: themeConfig.colors.secondaryAccentColor

        // Curated neutral-warm surfaces: Obsidian Titanium (Dark) & Alabaster Paper (Light)
        val canvas = if (isDark) Color(0xFF0B0B0C) else Color(0xFFF5F2EB)
        val canvasElevated = if (isDark) Color(0xFF131315) else Color(0xFFECE8DF)
        val surfaceSolid = if (isDark) Color(0xFF17171A) else Color(0xFFFAF8F3)
        val surfaceRaised = if (isDark) Color(0xFF212024) else Color(0xFFEAE5DB)

        val glassAlpha = if (blurIntensity <= 0.05f) {
            1.0f
        } else {
            val baseGlass = if (isDark) 0.72f else 0.78f
            (baseGlass + (1f - blurIntensity) * 0.16f).coerceIn(0.66f, 0.94f)
        }
        val glassStrongAlpha = if (blurIntensity <= 0.05f) {
            1.0f
        } else {
            (glassAlpha + 0.14f).coerceIn(0.82f, 0.96f)
        }

        val surfaceGlass = (if (isDark) Color(0xFF18181B) else Color(0xFFFAF8F3)).copy(alpha = glassAlpha)
        val surfaceGlassStrong = (if (isDark) Color(0xFF141417) else Color(0xFFFAF8F3)).copy(alpha = glassStrongAlpha)

        val accent = Contrast.ensureContrast(rawPrimary, surfaceSolid, Contrast.MIN_LARGE_TEXT_OR_UI_RATIO)
        val accentSecondary = Contrast.ensureContrast(rawSecondary, surfaceSolid, Contrast.MIN_LARGE_TEXT_OR_UI_RATIO)
        val onAccent = Contrast.onColor(accent)

        val lum = palette ?: WallpaperLuminance.fromFallbackColor(themeConfig.colors.backgroundColor)
        val veilTopAlpha: Float
        val veilBottomAlpha: Float
        val veilBaseColor: Color
        val directText: Color
        val directShadow: Color

        if (isDark) {
            veilBaseColor = Color(0xFF0A0A0B)
            veilTopAlpha = (0.32f + lum.topLuminance * 0.34f).coerceIn(0.30f, 0.68f)
            veilBottomAlpha = (0.44f + lum.bottomLuminance * 0.32f).coerceIn(0.42f, 0.76f)
            directText = Color(0xFFF5F2EC)
            directShadow = Color(0xCC000000)
        } else {
            if (lum.isTopBright) {
                veilBaseColor = Color(0xFFF5F2EB)
                veilTopAlpha = (0.38f + (1f - lum.topLuminance) * 0.25f).coerceIn(0.35f, 0.68f)
                veilBottomAlpha = (0.50f + (1f - lum.bottomLuminance) * 0.24f).coerceIn(0.50f, 0.76f)
                directText = Color(0xFF181614)
                directShadow = Color(0x66FFFFFF)
            } else {
                // Light mode chrome over a dark wallpaper: crisp alabaster clock over warm obsidian top veil
                veilBaseColor = Color(0xFF0A0A0B)
                veilTopAlpha = (0.36f + lum.topLuminance * 0.28f).coerceIn(0.35f, 0.64f)
                veilBottomAlpha = (0.50f + lum.bottomLuminance * 0.24f).coerceIn(0.50f, 0.74f)
                directText = Color(0xFFF5F2EC)
                directShadow = Color(0xB3000000)
            }
        }

        val textPrimary = if (isDark) Color(0xFFF5F2EC) else Color(0xFF181614)
        val textSecondary = if (isDark) Color(0xFFADA79E) else Color(0xFF5E5951)
        val textTertiary = if (isDark) Color(0xFF7A756D) else Color(0xFF847E75)
        val outlineSubtle = if (isDark) Color(0xFFF5F2EC).copy(alpha = 0.13f) else Color(0xFF181614).copy(alpha = 0.11f)
        val divider = if (isDark) Color(0xFFF5F2EC).copy(alpha = 0.07f) else Color(0xFF181614).copy(alpha = 0.07f)
        val success = if (isDark) Color(0xFF6FCF97) else Color(0xFF1E7E52)
        val warning = if (isDark) Color(0xFFE6B566) else Color(0xFF9C5D00)
        val error = if (isDark) Color(0xFFE56B6F) else Color(0xFFB83232)
        val info = if (isDark) Color(0xFFD4A373) else Color(0xFF8C5A2B)
        val focusRing = Contrast.ensureContrast(accent, surfaceSolid, Contrast.MIN_LARGE_TEXT_OR_UI_RATIO)
        val scrim = if (isDark) Color(0xA6000000) else Color(0x66181614)
        val surfaceSelected = accent.copy(alpha = if (isDark) 0.16f else 0.12f)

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
