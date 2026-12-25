package com.omnilauncher.app.themeengine

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Immutable
data class OmniThemeState(
    val config: ThemePackConfig = ThemePackConfig.default(),
    val dynamicMaterialYou: Boolean = false,
    val blurIntensity: Float = 0.7f,
    val iconShape: Shape = resolveIconShapeMask(ThemePackConfig.default().icons.shapeMask),
    val backgroundColor: Color = ThemePackConfig.default().colors.backgroundColor,
    val surfaceGlassColor: Color = ThemePackConfig.default().colors.surfaceGlassColor,
    val primaryAccentColor: Color = ThemePackConfig.default().colors.primaryAccentColor,
    val secondaryAccentColor: Color = ThemePackConfig.default().colors.secondaryAccentColor,
    val textPrimaryColor: Color = ThemePackConfig.default().colors.textPrimaryColor,
    val textSecondaryColor: Color = ThemePackConfig.default().colors.textSecondaryColor,
    val borderGlowColor: Color = ThemePackConfig.default().colors.borderGlowColor
) {
    val isDark: Boolean get() = config.isDark
}

val LocalOmniTheme = staticCompositionLocalOf { OmniThemeState() }

private data class ResolvedPaletteColors(
    val background: Color,
    val surfaceGlass: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderGlow: Color
)

private fun extractLegacyWallpaperAccents(context: Context): Pair<Color, Color>? {
    return runCatching {
        val wm = WallpaperManager.getInstance(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            if (colors != null) {
                val primary = Color(colors.primaryColor.toArgb())
                val secondary = Color((colors.secondaryColor ?: colors.tertiaryColor ?: colors.primaryColor).toArgb())
                return@runCatching primary to secondary
            }
        }
        val drawable = wm.drawable ?: return@runCatching null
        val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            Bitmap.createScaledBitmap(drawable.bitmap, 72, 72, true)
        } else {
            Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888).also { b ->
                val c = Canvas(b)
                drawable.setBounds(0, 0, 72, 72)
                drawable.draw(c)
            }
        }
        val palette = Palette.from(bmp).maximumColorCount(8).generate()
        val primaryInt = palette.getVibrantColor(palette.getDominantColor(0))
        val secondaryInt = palette.getLightVibrantColor(palette.getMutedColor(primaryInt))
        if (primaryInt == 0) null else Color(primaryInt) to Color(secondaryInt)
    }.getOrNull()
}

@Composable
fun OmniThemeProvider(
    themeConfig: ThemePackConfig,
    dynamicMaterialYou: Boolean,
    blurIntensity: Float,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var wallpaperVersion by remember { mutableIntStateOf(0) }

    DisposableEffect(context, dynamicMaterialYou) {
        if (!dynamicMaterialYou || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            onDispose { }
        } else {
            val wm = WallpaperManager.getInstance(context)
            val listener = WallpaperManager.OnColorsChangedListener { _: WallpaperColors?, which: Int ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    wallpaperVersion += 1
                }
            }
            val handler = Handler(Looper.getMainLooper())
            runCatching { wm.addOnColorsChangedListener(listener, handler) }
            onDispose {
                runCatching { wm.removeOnColorsChangedListener(listener) }
            }
        }
    }

    val resolvedColors = remember(themeConfig, dynamicMaterialYou, wallpaperVersion, context) {
        if (dynamicMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynamicScheme = if (themeConfig.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            ResolvedPaletteColors(
                background = dynamicScheme.background,
                surfaceGlass = dynamicScheme.surfaceVariant.copy(alpha = 0.72f),
                primaryAccent = dynamicScheme.primary,
                secondaryAccent = dynamicScheme.tertiary,
                textPrimary = dynamicScheme.onBackground,
                textSecondary = dynamicScheme.onSurfaceVariant,
                borderGlow = dynamicScheme.primary.copy(alpha = 0.45f)
            )
        } else if (dynamicMaterialYou) {
            val accents = extractLegacyWallpaperAccents(context)
            if (accents != null) {
                val (p, s) = accents
                ResolvedPaletteColors(
                    background = themeConfig.colors.backgroundColor,
                    surfaceGlass = themeConfig.colors.surfaceGlassColor,
                    primaryAccent = p,
                    secondaryAccent = s,
                    textPrimary = themeConfig.colors.textPrimaryColor,
                    textSecondary = themeConfig.colors.textSecondaryColor,
                    borderGlow = p.copy(alpha = 0.45f)
                )
            } else {
                ResolvedPaletteColors(
                    background = themeConfig.colors.backgroundColor,
                    surfaceGlass = themeConfig.colors.surfaceGlassColor,
                    primaryAccent = themeConfig.colors.primaryAccentColor,
                    secondaryAccent = themeConfig.colors.secondaryAccentColor,
                    textPrimary = themeConfig.colors.textPrimaryColor,
                    textSecondary = themeConfig.colors.textSecondaryColor,
                    borderGlow = themeConfig.colors.borderGlowColor
                )
            }
        } else {
            ResolvedPaletteColors(
                background = themeConfig.colors.backgroundColor,
                surfaceGlass = themeConfig.colors.surfaceGlassColor,
                primaryAccent = themeConfig.colors.primaryAccentColor,
                secondaryAccent = themeConfig.colors.secondaryAccentColor,
                textPrimary = themeConfig.colors.textPrimaryColor,
                textSecondary = themeConfig.colors.textSecondaryColor,
                borderGlow = themeConfig.colors.borderGlowColor
            )
        }
    }

    val omniState = remember(themeConfig, dynamicMaterialYou, blurIntensity, resolvedColors) {
        OmniThemeState(
            config = themeConfig,
            dynamicMaterialYou = dynamicMaterialYou,
            blurIntensity = blurIntensity.coerceIn(0f, 1f),
            iconShape = resolveIconShapeMask(themeConfig.icons.shapeMask),
            backgroundColor = resolvedColors.background,
            surfaceGlassColor = resolvedColors.surfaceGlass,
            primaryAccentColor = resolvedColors.primaryAccent,
            secondaryAccentColor = resolvedColors.secondaryAccent,
            textPrimaryColor = resolvedColors.textPrimary,
            textSecondaryColor = resolvedColors.textSecondary,
            borderGlowColor = resolvedColors.borderGlow
        )
    }

    val materialScheme = remember(omniState) {
        if (omniState.isDark) {
            darkColorScheme(
                primary = omniState.primaryAccentColor,
                secondary = omniState.secondaryAccentColor,
                background = omniState.backgroundColor,
                surface = omniState.surfaceGlassColor,
                onBackground = omniState.textPrimaryColor,
                onSurface = omniState.textPrimaryColor
            )
        } else {
            lightColorScheme(
                primary = omniState.primaryAccentColor,
                secondary = omniState.secondaryAccentColor,
                background = omniState.backgroundColor,
                surface = omniState.surfaceGlassColor,
                onBackground = omniState.textPrimaryColor,
                onSurface = omniState.textPrimaryColor
            )
        }
    }

    CompositionLocalProvider(LocalOmniTheme provides omniState) {
        MaterialTheme(colorScheme = materialScheme, content = content)
    }
}

private class PolygonShape(private val sides: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val radius = min(size.width, size.height) / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0 until sides) {
            val angle = Math.toRadians((360.0 / sides) * i - 90.0)
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private class ShieldShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            moveTo(size.width * 0.5f, 0f)
            lineTo(size.width * 0.94f, size.height * 0.16f)
            lineTo(size.width * 0.88f, size.height * 0.64f)
            quadraticTo(size.width * 0.72f, size.height * 0.90f, size.width * 0.5f, size.height)
            quadraticTo(size.width * 0.28f, size.height * 0.90f, size.width * 0.12f, size.height * 0.64f)
            lineTo(size.width * 0.06f, size.height * 0.16f)
            close()
        }
        return Outline.Generic(path)
    }
}
