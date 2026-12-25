package com.omnilauncher.app.ui.themestore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.rememberThemeThumbnail
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface

/**
 * One Omni v6 Quick Theme Strip.
 * Uses static cached thumbnails (no live AnimatedThemeBackground in strip items) and 48dp targets.
 */
@Composable
fun QuickThemeStripSheet(
    visible: Boolean,
    activeTheme: ThemePackConfig,
    themes: List<ThemePackConfig>,
    onApplyTheme: (String) -> Unit,
    onCycleNext: () -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenCustomCreator: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current

    AnimatedVisibility(
        visible = visible,
        enter = if (tokens.motion.reducedMotion) fadeIn() else slideInVertically { -it / 2 } + fadeIn(),
        exit = if (tokens.motion.reducedMotion) fadeOut() else slideOutVertically { -it / 2 } + fadeOut(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassSurface(shape = tokens.radii.sheet, strong = true)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACTIVE THEME",
                        style = tokens.typography.labelMedium,
                        color = tokens.colors.accent
                    )
                    Text(
                        text = activeTheme.name,
                        style = tokens.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OmniIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Cycle next theme",
                        tonal = true,
                        onClick = onCycleNext
                    )
                    OmniIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close quick theme strip",
                        tonal = true,
                        onClick = onDismiss
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(themes.take(18), key = { it.themeId }) { theme ->
                    QuickThemeCard(
                        theme = theme,
                        isSelected = theme.themeId == activeTheme.themeId,
                        onClick = { onApplyTheme(theme.themeId) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OmniButton(
                    label = "Browse All",
                    icon = Icons.Rounded.Palette,
                    style = OmniButtonStyle.PRIMARY,
                    onClick = onOpenThemeHub,
                    modifier = Modifier.weight(1f)
                )
                OmniButton(
                    label = "Create",
                    icon = Icons.Rounded.Add,
                    style = OmniButtonStyle.SECONDARY,
                    onClick = onOpenCustomCreator,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickThemeCard(
    theme: ThemePackConfig,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val thumb by rememberThemeThumbnail(theme)

    Surface(
        onClick = onClick,
        shape = tokens.radii.control,
        color = tokens.colors.surfaceSolid,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) tokens.colors.accent else tokens.colors.outlineSubtle
        ),
        modifier = Modifier
            .width(96.dp)
            .height(112.dp)
            .semantics {
                contentDescription = if (isSelected) "${theme.name}, active theme" else "Apply ${theme.name}"
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(theme.colors.backgroundColor, theme.colors.primaryAccentColor.copy(alpha = 0.45f))
                    )
                )
        ) {
            val loadedThumb = thumb
            if (loadedThumb != null) {
                Image(
                    bitmap = loadedThumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                    )
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = tokens.colors.onAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = theme.name,
                style = tokens.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}
