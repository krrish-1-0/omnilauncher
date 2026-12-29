package com.omnilauncher.app.ui.design

import android.net.Uri
import android.os.Build
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.omnilauncher.app.themeengine.LiveWallpaperMotionLayer
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.AnimatedBgType
import com.omnilauncher.app.themeengine.AnimatedThemeBackground
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.OmniThemeState
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.ThemeResolver
import com.omnilauncher.app.themeengine.WallpaperLuminance
import com.omnilauncher.app.themeengine.WallpaperPaletteExtractor
import com.omnilauncher.app.themeengine.resolveIconShapeMask
import com.omnilauncher.app.ui.design.tokens.OmniTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * Shared Haze backdrop-blur state provided once by [OmniBackdrop] at the launcher shell.
 */
val LocalOmniHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Single authoritative One Omni v6 design token provider.
 */
val LocalOmniTokens = staticCompositionLocalOf<OmniTokens> {
    ThemeResolver.resolve(
        themeConfig = ThemePackConfig.default(),
        settings = LauncherSettings(),
        palette = null,
        systemDark = true
    ).tokens
}

/**
 * Root theme provider for OmniLauncher v6 ("One Omni").
 * Replaces nested OmniThemeProvider + ProvideOmniDesignSystem with a single resolved source of truth.
 */
@Composable
fun ProvideOmniTheme(
    themeConfig: ThemePackConfig,
    settings: LauncherSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val layoutPolicy = rememberOmniLayoutPolicy()

    val palette by produceState<WallpaperLuminance?>(
        initialValue = null,
        key1 = themeConfig.themeId,
        key2 = themeConfig.backgroundEffect.wallpaper,
        key3 = settings.customWallpaperUri
    ) {
        value = WallpaperPaletteExtractor.extract(context, themeConfig, settings.customWallpaperUri)
    }

    val isDark = remember(settings.darkThemeMode, systemDark) {
        ThemeResolver.resolveIsDark(settings.darkThemeMode, systemDark)
    }

    val dynamicOverrides = remember(settings.dynamicMaterialYou, isDark, context) {
        if (settings.dynamicMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            scheme.primary to scheme.tertiary
        } else {
            null
        }
    }

    val resolved = remember(
        themeConfig,
        settings.darkThemeMode,
        settings.blurIntensity,
        settings.reducedMotionEnabled,
        settings.performanceMode,
        settings.liveWallpaperBgEnabled,
        settings.dynamicMaterialYou,
        settings.fontScale,
        settings.accentColorHex,
        palette,
        systemDark,
        dynamicOverrides
    ) {
        ThemeResolver.resolve(
            themeConfig = themeConfig,
            settings = settings,
            palette = palette,
            systemDark = systemDark,
            dynamicPrimaryOverride = dynamicOverrides?.first,
            dynamicSecondaryOverride = dynamicOverrides?.second
        )
    }

    // Bridge LocalOmniTheme from resolved One Omni tokens so any remaining theme consumers
    // automatically obey interface mode (Light/Dark/System) and WCAG-checked accents.
    val bridgedOmniTheme = remember(themeConfig, resolved, settings.blurIntensity, settings.dynamicMaterialYou) {
        OmniThemeState(
            config = themeConfig,
            dynamicMaterialYou = settings.dynamicMaterialYou,
            blurIntensity = settings.blurIntensity.coerceIn(0f, 1f),
            iconShape = resolveIconShapeMask(themeConfig.icons.shapeMask),
            backgroundColor = resolved.tokens.colors.canvas,
            surfaceGlassColor = resolved.tokens.colors.surfaceGlass,
            primaryAccentColor = resolved.tokens.colors.accent,
            secondaryAccentColor = resolved.tokens.colors.accentSecondary,
            textPrimaryColor = resolved.tokens.colors.textPrimary,
            textSecondaryColor = resolved.tokens.colors.textSecondary,
            borderGlowColor = resolved.tokens.colors.outlineSubtle
        )
    }

    CompositionLocalProvider(
        LocalOmniTokens provides resolved.tokens,
        LocalOmniColors provides resolved.legacyColorTokens,
        LocalReducedMotion provides resolved.reducedMotion,
        LocalOmniLayoutPolicy provides layoutPolicy,
        LocalOmniTheme provides bridgedOmniTheme
    ) {
        MaterialTheme(
            colorScheme = resolved.materialColorScheme,
            typography = resolved.tokens.typography.toMaterialTypography(),
            content = content
        )
    }
}

/**
 * Single root wallpaper + adaptive top/bottom readability veil + Haze source for the launcher shell.
 * Eliminates duplicate AnimatedThemeBackground instances across pager pages.
 */
@Composable
fun OmniBackdrop(
    themeConfig: ThemePackConfig,
    settings: LauncherSettings,
    scrollFraction: Float = 0.5f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalOmniTokens.current
    val hazeState = remember { HazeState() }
    val clampedScroll = scrollFraction.coerceIn(0f, 1f)

    CompositionLocalProvider(LocalOmniHazeState provides if (tokens.useBlur) hazeState else null) {
        Box(modifier = modifier.fillMaxSize()) {
            val parallaxModifier = if (!tokens.motion.reducedMotion) {
                Modifier.graphicsLayer {
                    scaleX = 1.09f
                    scaleY = 1.09f
                    translationX = (0.5f - clampedScroll) * 44f * density
                }
            } else {
                Modifier
            }
            val bgModifier = if (tokens.useBlur) {
                Modifier
                    .fillMaxSize()
                    .then(parallaxModifier)
                    .hazeSource(state = hazeState)
            } else {
                Modifier
                    .fillMaxSize()
                    .then(parallaxModifier)
            }

            if (settings.liveWallpaperBgEnabled) {
                LiveWallpaperMotionLayer(
                    modeId = settings.wallpaperAnimationMode,
                    accentColor = tokens.colors.accent,
                    secondaryColor = tokens.colors.accentSecondary,
                    reducedMotion = tokens.motion.reducedMotion,
                    speedMultiplier = settings.animationSpeedMultiplier,
                    modifier = bgModifier
                ) {
                    if (settings.customWallpaperUri.isNotBlank()) {
                        val model: Any = remember(settings.customWallpaperUri) {
                            if (settings.customWallpaperUri.startsWith("/")) {
                                java.io.File(settings.customWallpaperUri)
                            } else {
                                Uri.parse(settings.customWallpaperUri)
                            }
                        }
                        AsyncImage(
                            model = model,
                            contentDescription = "Custom wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AnimatedThemeBackground(
                            bgType = if (tokens.liveBackgroundAllowed) {
                                themeConfig.resolvedAnimatedBgType
                            } else {
                                AnimatedBgType.NONE
                            },
                            animationSpeed = settings.animationSpeedMultiplier * themeConfig.backgroundEffect.animationSpeed,
                            primaryColor = tokens.colors.accent,
                            secondaryColor = tokens.colors.accentSecondary,
                            backgroundColor = tokens.colors.canvas,
                            gyroParallaxEnabled = settings.gyroParallaxEnabled && !tokens.motion.reducedMotion,
                            performanceMode = settings.performanceMode,
                            wallpaperName = themeConfig.backgroundEffect.wallpaper,
                            overlayStyle = if (tokens.liveBackgroundAllowed) themeConfig.backgroundEffect.overlay else "NONE",
                            reducedMotion = tokens.motion.reducedMotion,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Box(
                    modifier = bgModifier.background(tokens.colors.canvas)
                )
            }

            // User-configured dim alpha
            if (settings.wallpaperDimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            (if (tokens.colors.isDark) Color.Black else tokens.colors.canvas)
                                .copy(alpha = settings.wallpaperDimAlpha.coerceIn(0f, 0.72f))
                        )
                )
            }

            // Adaptive top readability veil (0%..28% height) for clock & status chips
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.28f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.colors.veilTop, Color.Transparent)
                        )
                    )
            )

            // Adaptive bottom readability veil (0%..42% height) for dock & page indicator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.42f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, tokens.colors.veilBottom)
                        )
                    )
            )

            content()
        }
    }
}

/**
 * One Omni sculpted anodized glass surface modifier.
 * Combines backdrop blur (or tactile matte fallback) with a subtle top-down specular catch-light
 * and chamfered metallic rim so surfaces feel physical rather than flat.
 */
fun Modifier.omniGlassSurface(
    shape: Shape,
    strong: Boolean = false,
    borderWidth: Dp = 0.9.dp,
    accentBorder: Boolean = false
): Modifier = composed {
    val tokens = LocalOmniTokens.current
    val hazeState = LocalOmniHazeState.current
    val isDark = tokens.colors.isDark
    val fill = if (strong) tokens.colors.surfaceGlassStrong else tokens.colors.surfaceGlass

    val specularSheen = remember(isDark, strong, accentBorder, tokens.colors.accent) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    (if (accentBorder) tokens.colors.accent else Color(0xFFF5F2EC)).copy(alpha = if (strong) 0.11f else 0.07f),
                    Color(0xFFF5F2EC).copy(alpha = 0.02f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (strong) 0.62f else 0.44f),
                    Color.White.copy(alpha = 0.12f),
                    Color.Transparent,
                    Color(0xFF181614).copy(alpha = 0.04f)
                )
            )
        }
    }

    val rimBrush = remember(isDark, accentBorder, tokens.colors.accent, tokens.colors.accentSecondary) {
        when {
            accentBorder -> Brush.linearGradient(
                colors = listOf(
                    tokens.colors.accent.copy(alpha = 0.85f),
                    tokens.colors.accentSecondary.copy(alpha = 0.45f),
                    tokens.colors.accent.copy(alpha = 0.22f)
                )
            )
            isDark -> Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF5F2EC).copy(alpha = 0.28f),
                    Color(0xFFF5F2EC).copy(alpha = 0.09f),
                    Color.Black.copy(alpha = 0.26f)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0xFF181614).copy(alpha = 0.10f),
                    Color(0xFF181614).copy(alpha = 0.16f)
                )
            )
        }
    }

    val backdropModifier = if (hazeState != null && tokens.useBlur) {
        val style = remember(fill, tokens.blurRadius) {
            HazeStyle(
                backgroundColor = fill,
                tint = HazeTint(fill.copy(alpha = (fill.alpha * 0.70f).coerceIn(0.28f, 0.80f))),
                blurRadius = tokens.blurRadius
            )
        }
        Modifier.hazeEffect(state = hazeState, style = style)
    } else {
        Modifier.background(fill)
    }

    this
        .clip(shape)
        .then(backdropModifier)
        .background(specularSheen)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * One Omni press scale feedback that honors [OmniMotionTokens.allowPressScale] (reduced motion).
 */
fun Modifier.omniPressScale(
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val tokens = LocalOmniTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && tokens.motion.allowPressScale) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "omniPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}
