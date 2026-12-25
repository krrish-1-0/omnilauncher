package com.omnilauncher.app.ui.design.tokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One Omni v6 semantic color tokens.
 * Mode (dark/light/system) controls chrome & surfaces; theme controls wallpaper & accent.
 */
@Immutable
data class OmniColorPalette(
    val isDark: Boolean,
    val canvas: Color,
    val canvasElevated: Color,
    val surfaceGlass: Color,
    val surfaceGlassStrong: Color,
    val surfaceSolid: Color,
    val surfaceRaised: Color,
    val surfaceSelected: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val outlineSubtle: Color,
    val divider: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color,
    val focusRing: Color,
    val scrim: Color,
    val veilTop: Color,
    val veilBottom: Color,
    val directWallpaperText: Color,
    val directWallpaperShadow: Color
)

@Immutable
data class OmniTypographyTokens(
    val fontScale: Float = 1.0f,
    val displayHero: TextStyle,
    val headlineLarge: TextStyle,
    val headlineSmall: TextStyle,
    val titleMedium: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val labelLarge: TextStyle,
    val labelMedium: TextStyle,
    val labelSmall: TextStyle
) {
    fun toMaterialTypography(): Typography = Typography(
        displayLarge = displayHero,
        headlineLarge = headlineLarge,
        headlineSmall = headlineSmall,
        titleMedium = titleMedium,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall
    )

    companion object {
        fun scaled(rawFontScale: Float, uiFamily: FontFamily = FontFamily.SansSerif): OmniTypographyTokens {
            val s = rawFontScale.coerceIn(0.85f, 1.25f)
            return OmniTypographyTokens(
                fontScale = s,
                displayHero = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (58f * s).sp,
                    lineHeight = (62f * s).sp,
                    letterSpacing = (-1.8).sp,
                    fontFeatureSettings = "tnum"
                ),
                headlineLarge = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (28f * s).sp,
                    lineHeight = (34f * s).sp,
                    letterSpacing = (-0.5).sp
                ),
                headlineSmall = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (20f * s).sp,
                    lineHeight = (26f * s).sp,
                    letterSpacing = (-0.2).sp
                ),
                titleMedium = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (16f * s).sp,
                    lineHeight = (22f * s).sp
                ),
                bodyLarge = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = (15f * s).sp,
                    lineHeight = (22f * s).sp
                ),
                bodyMedium = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = (13f * s).sp,
                    lineHeight = (18f * s).sp
                ),
                labelLarge = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (13f * s).sp,
                    lineHeight = (18f * s).sp,
                    letterSpacing = 0.1.sp
                ),
                labelMedium = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (12f * s).coerceAtLeast(12f).sp,
                    lineHeight = (16f * s).sp,
                    letterSpacing = 0.2.sp
                ),
                labelSmall = TextStyle(
                    fontFamily = uiFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (11f * s).coerceAtLeast(11f).sp,
                    lineHeight = (14f * s).sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

@Immutable
data class OmniDimens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val minTouchTarget: Dp = 48.dp,
    val minRowHeight: Dp = 56.dp,
    val iconStandard: Dp = 24.dp,
    val iconCompact: Dp = 20.dp
)

@Immutable
data class OmniRadii(
    val control: RoundedCornerShape = RoundedCornerShape(12.dp),
    val card: RoundedCornerShape = RoundedCornerShape(20.dp),
    val sheet: RoundedCornerShape = RoundedCornerShape(28.dp),
    val bottomSheetTop: RoundedCornerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    val pill: androidx.compose.foundation.shape.CornerBasedShape = CircleShape
)

@Immutable
data class OmniMotionTokens(
    val reducedMotion: Boolean,
    val instantMs: Int = 0,
    val fastMs: Int = if (reducedMotion) 0 else 120,
    val standardMs: Int = if (reducedMotion) 80 else 180,
    val emphasizedMs: Int = if (reducedMotion) 100 else 260,
    val slowMs: Int = if (reducedMotion) 120 else 400,
    val allowPressScale: Boolean = !reducedMotion,
    val allowAmbientMotion: Boolean = !reducedMotion
)

@Immutable
data class OmniTokens(
    val colors: OmniColorPalette,
    val typography: OmniTypographyTokens,
    val dimens: OmniDimens = OmniDimens(),
    val radii: OmniRadii = OmniRadii(),
    val motion: OmniMotionTokens,
    val useBlur: Boolean,
    val blurRadius: Dp,
    val liveBackgroundAllowed: Boolean
)
