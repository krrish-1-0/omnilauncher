package com.omnilauncher.app.ui.design.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.core.util.Contrast
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.rememberThemeThumbnail
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface

enum class OmniButtonStyle {
    PRIMARY,
    SECONDARY,
    TONAL,
    DANGER,
    GHOST
}

@Composable
fun OmniButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: OmniButtonStyle = OmniButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val tokens = LocalOmniTokens.current
    val containerColor = when (style) {
        OmniButtonStyle.PRIMARY -> tokens.colors.accent
        OmniButtonStyle.SECONDARY -> tokens.colors.surfaceRaised
        OmniButtonStyle.TONAL -> tokens.colors.surfaceSelected
        OmniButtonStyle.DANGER -> tokens.colors.error
        OmniButtonStyle.GHOST -> Color.Transparent
    }
    val contentColor = when (style) {
        OmniButtonStyle.PRIMARY -> tokens.colors.onAccent
        OmniButtonStyle.SECONDARY -> tokens.colors.textPrimary
        OmniButtonStyle.TONAL -> tokens.colors.accent
        OmniButtonStyle.DANGER -> Contrast.onColor(tokens.colors.error)
        OmniButtonStyle.GHOST -> tokens.colors.accent
    }
    val border = when (style) {
        OmniButtonStyle.SECONDARY -> BorderStroke(1.dp, tokens.colors.outlineSubtle)
        OmniButtonStyle.TONAL -> BorderStroke(1.dp, tokens.colors.accent.copy(alpha = 0.35f))
        else -> null
    }

    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = tokens.dimens.minTouchTarget),
        shape = tokens.radii.control,
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = tokens.colors.surfaceRaised.copy(alpha = 0.55f),
            disabledContentColor = tokens.colors.textTertiary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = tokens.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OmniIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    tonal: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp
) {
    val tokens = LocalOmniTokens.current
    val bg = if (tonal) tokens.colors.surfaceRaised else Color.Transparent
    val resolvedTint = when {
        !enabled -> tokens.colors.textTertiary
        tint != null -> tint
        else -> tokens.colors.textPrimary
    }
    Box(
        modifier = modifier
            .sizeIn(minWidth = tokens.dimens.minTouchTarget, minHeight = tokens.dimens.minTouchTarget)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun OmniSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val tokens = LocalOmniTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.dimens.minRowHeight)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .semantics {
                stateDescription = if (checked) "On" else "Off"
            }
            .padding(horizontal = tokens.dimens.md, vertical = tokens.dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.dimens.sm)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(tokens.radii.control)
                    .background(tokens.colors.surfaceRaised),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) tokens.colors.accent else tokens.colors.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = tokens.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = tokens.typography.bodyMedium,
                    color = tokens.colors.textSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.colors.onAccent,
                checkedTrackColor = tokens.colors.accent,
                uncheckedThumbColor = tokens.colors.textSecondary,
                uncheckedTrackColor = tokens.colors.surfaceRaised
            )
        )
    }
}

@Composable
fun <T> OmniSegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(tokens.radii.control)
            .background(tokens.colors.surfaceRaised)
            .border(1.dp, tokens.colors.outlineSubtle, tokens.radii.control)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selectedOption
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) tokens.colors.accent else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(value) }
                    .semantics {
                        selected = isSelected
                        contentDescription = label
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = tokens.typography.labelLarge,
                    color = if (isSelected) tokens.colors.onAccent else tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 48dp accessible filter chip with non-color selected indicator (check icon).
 */
@Composable
fun OmniFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val bg = if (selected) tokens.colors.accent else tokens.colors.surfaceRaised
    val fg = if (selected) tokens.colors.onAccent else tokens.colors.textPrimary
    val border = if (selected) tokens.colors.accent else tokens.colors.outlineSubtle

    Box(
        modifier = modifier
            .heightIn(min = tokens.dimens.minTouchTarget)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = if (selected) "$label, selected" else label
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = tokens.typography.labelLarge,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OmniColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val checkColor = Contrast.onColor(color)
    Box(
        modifier = modifier
            .size(tokens.dimens.minTouchTarget)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = if (selected) "$label, selected" else label
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) tokens.colors.textPrimary else tokens.colors.outlineSubtle,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Accessible Home/Focus page indicator with 48dp hit targets for Focus chip, page dots,
 * and optional Add Page control in edit mode.
 */
@Composable
fun OmniPageIndicator(
    pageCount: Int,
    currentPage: Int,
    showFocusChip: Boolean,
    isEditMode: Boolean,
    canAddPage: Boolean,
    onSelectPage: (Int) -> Unit,
    onOpenFocusHub: () -> Unit,
    onAddPage: () -> Unit,
    scrollPosition: Float = currentPage.toFloat(),
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Row(
        modifier = modifier
            .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.85.dp)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showFocusChip) {
            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Tab, onClick = onOpenFocusHub)
                    .semantics { contentDescription = "Open Focus Hub" }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Spa,
                    contentDescription = null,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Focus",
                    style = tokens.typography.labelMedium,
                    color = tokens.colors.textPrimary,
                    maxLines = 1
                )
            }
        }

        repeat(pageCount) { idx ->
            val distance = kotlin.math.abs(scrollPosition - idx.toFloat()).coerceIn(0f, 1f)
            val activeFraction = 1f - distance
            val isCurrent = idx == currentPage
            val pillWidth = (7f + 19f * activeFraction).dp
            val pillColor = androidx.compose.ui.graphics.lerp(
                tokens.colors.textSecondary.copy(alpha = 0.42f),
                tokens.colors.accent,
                activeFraction
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 30.dp, minHeight = 38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Tab) { onSelectPage(idx) }
                    .semantics {
                        selected = isCurrent
                        contentDescription = "Home page ${idx + 1} of $pageCount"
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(pillColor)
                )
            }
        }

        if (isEditMode && canAddPage) {
            OmniIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Add home page",
                onClick = onAddPage,
                tint = tokens.colors.accent,
                iconSize = 18.dp
            )
        }
    }
}

/**
 * Static cached preview card for Theme Hub & Quick Theme Strip.
 * Never instantiates AnimatedThemeBackground inside Lazy lists.
 */
@Composable
fun OmniThemePreviewCard(
    theme: ThemePackConfig,
    isActive: Boolean,
    isFavorite: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenOverflow: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val thumbnail by rememberThemeThumbnail(theme)

    Surface(
        onClick = onSelect,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = buildString {
                    append(theme.name)
                    append(", ")
                    append(theme.category.lowercase())
                    if (isActive) append(", currently applied")
                }
            },
        shape = tokens.radii.card,
        color = tokens.colors.surfaceSolid,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) tokens.colors.accent else tokens.colors.outlineSubtle
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                theme.colors.backgroundColor,
                                theme.colors.primaryAccentColor.copy(alpha = 0.45f),
                                theme.colors.secondaryAccentColor.copy(alpha = 0.30f)
                            )
                        )
                    )
            ) {
                val loadedThumb = thumbnail
                if (loadedThumb != null) {
                    Image(
                        bitmap = loadedThumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom contrast gradient inside thumbnail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )

                // Top-left Applied badge (only when active)
                if (isActive) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.accent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = tokens.colors.onAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Applied",
                            style = tokens.typography.labelMedium,
                            color = tokens.colors.onAccent
                        )
                    }
                }

                // Top-right 48dp Favorite button (separate from overflow/delete)
                OmniIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove ${theme.name} from favorites" else "Add ${theme.name} to favorites",
                    onClick = onToggleFavorite,
                    tint = if (isFavorite) Color(0xFFFF6B81) else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                )

                // Bottom-left palette swatch preview dots
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.46f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(theme.colors.primaryAccentColor))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(theme.colors.secondaryAccentColor))
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(theme.colors.backgroundColor)
                            .border(0.6.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = theme.name,
                        style = tokens.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = theme.category.lowercase().replaceFirstChar { it.uppercase() },
                        style = tokens.typography.labelMedium,
                        color = tokens.colors.textSecondary,
                        maxLines = 1
                    )
                }
                if (onOpenOverflow != null) {
                    OmniIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More actions for ${theme.name}",
                        onClick = onOpenOverflow,
                        tint = tokens.colors.textSecondary,
                        iconSize = 20.dp
                    )
                }
            }
        }
    }
}

@Composable
fun OmniHeadingText(
    text: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Text(
        text = text,
        style = tokens.typography.labelLarge,
        color = tokens.colors.textSecondary,
        modifier = modifier
            .semantics { heading() }
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

@Composable
fun OmniSectionDivider(modifier: Modifier = Modifier) {
    val tokens = LocalOmniTokens.current
    HorizontalDivider(
        modifier = modifier.padding(horizontal = tokens.dimens.md),
        thickness = 1.dp,
        color = tokens.colors.divider
    )
}
