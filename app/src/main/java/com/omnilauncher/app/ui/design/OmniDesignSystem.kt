package com.omnilauncher.app.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.themeengine.LocalOmniTheme
import kotlin.math.roundToInt

/**
 * Unified OmniLauncher Design System (Spec Section 4).
 * Calm, modern Android visual language: deep neutral graphite dark theme (default) + clean light theme,
 * restrained adaptive accent, clear hierarchy, accessible touch targets (>= 48dp), and reduced-motion awareness.
 */
@Immutable
data class OmniColorTokens(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSelected: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color,
    val outline: Color,
    val divider: Color,
    val focusRing: Color,
    val scrim: Color
)

object OmniSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val minRowHeight = 56.dp
    val minTouchTarget = 48.dp
}

object OmniShapes {
    val control = RoundedCornerShape(12.dp)
    val card = RoundedCornerShape(16.dp)
    val panel = RoundedCornerShape(22.dp)
    val pill = CircleShape
}

val LocalOmniColors = staticCompositionLocalOf {
    darkOmniColorTokens(
        accentPrimary = Color(0xFFE6C79C),
        accentSecondary = Color(0xFFDF7A5E)
    )
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun darkOmniColorTokens(accentPrimary: Color, accentSecondary: Color): OmniColorTokens = OmniColorTokens(
    isDark = true,
    background = Color(0xFF0B0B0C),
    surface = Color(0xFF17171A),
    surfaceElevated = Color(0xFF212024),
    surfaceSelected = accentPrimary.copy(alpha = 0.16f),
    textPrimary = Color(0xFFF5F2EC),
    textSecondary = Color(0xFFADA79E),
    textTertiary = Color(0xFF7A756D),
    accentPrimary = accentPrimary,
    accentSecondary = accentSecondary,
    success = Color(0xFF6FCF97),
    warning = Color(0xFFE6B566),
    error = Color(0xFFE56B6F),
    info = Color(0xFFD4A373),
    outline = Color(0x22F5F2EC),
    divider = Color(0x12F5F2EC),
    focusRing = accentPrimary,
    scrim = Color(0xA6000000)
)

fun lightOmniColorTokens(accentPrimary: Color, accentSecondary: Color): OmniColorTokens = OmniColorTokens(
    isDark = false,
    background = Color(0xFFF5F2EB),
    surface = Color(0xFFFAF8F3),
    surfaceElevated = Color(0xFFEAE5DB),
    surfaceSelected = accentPrimary.copy(alpha = 0.12f),
    textPrimary = Color(0xFF181614),
    textSecondary = Color(0xFF5E5951),
    textTertiary = Color(0xFF847E75),
    accentPrimary = accentPrimary,
    accentSecondary = accentSecondary,
    success = Color(0xFF1E7E52),
    warning = Color(0xFF9C5D00),
    error = Color(0xFFB83232),
    info = Color(0xFF8C5A2B),
    outline = Color(0x1C181614),
    divider = Color(0x12181614),
    focusRing = accentPrimary,
    scrim = Color(0x66181614)
)

@Composable
fun ProvideOmniDesignSystem(
    darkThemeMode: String = "DARK",
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val activeTheme = LocalOmniTheme.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkThemeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> systemDark
        else -> true
    }
    val tokens = remember(useDark, activeTheme.primaryAccentColor, activeTheme.secondaryAccentColor) {
        if (useDark) {
            darkOmniColorTokens(activeTheme.primaryAccentColor, activeTheme.secondaryAccentColor)
        } else {
            lightOmniColorTokens(activeTheme.primaryAccentColor, activeTheme.secondaryAccentColor)
        }
    }
    CompositionLocalProvider(
        LocalOmniColors provides tokens,
        LocalReducedMotion provides reducedMotion,
        content = content
    )
}

enum class OmniCardVariant {
    Flat,
    Elevated,
    Outlined
}

enum class OmniStatusState {
    Active,
    Inactive,
    NeedsPermission,
    Unavailable,
    Error
}

/** 1. OmniScaffold: consistent insets, graphite/light background, top bar, and snackbar host. */
@Composable
fun OmniScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val colors = LocalOmniColors.current
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentColor = colors.textPrimary,
        topBar = topBar,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        content = content
    )
}

/** 2. OmniTopBar: consistent back navigation (48dp target), title, optional subtitle, and trailing actions. */
@Composable
fun OmniTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalOmniColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = OmniSpacing.xs, vertical = OmniSpacing.xs)
                .heightIn(min = OmniSpacing.minRowHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(OmniSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
            } else {
                Spacer(Modifier.width(OmniSpacing.xs))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = OmniSpacing.xs)
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

/** 3. OmniSectionHeader: section title plus optional trailing action. */
@Composable
fun OmniSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LocalOmniColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OmniSpacing.xxs, vertical = OmniSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
            ) {
                Text(
                    text = actionLabel,
                    color = colors.accentPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** 4. OmniCard: restrained Flat, Elevated, or Outlined surface container (no forced neon glow). */
@Composable
fun OmniCard(
    modifier: Modifier = Modifier,
    variant: OmniCardVariant = OmniCardVariant.Flat,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(OmniSpacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalOmniColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val containerColor = when (variant) {
        OmniCardVariant.Flat -> colors.surface
        OmniCardVariant.Elevated -> colors.surfaceElevated
        OmniCardVariant.Outlined -> colors.background
    }
    val border = when (variant) {
        OmniCardVariant.Outlined -> BorderStroke(1.dp, colors.outline)
        OmniCardVariant.Flat -> BorderStroke(0.5.dp, colors.divider)
        OmniCardVariant.Elevated -> BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.7f))
    }
    val elevation = if (variant == OmniCardVariant.Elevated) 2.dp else 0.dp

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = colors.textPrimary,
            border = border,
            shadowElevation = elevation
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = colors.textPrimary,
            border = border,
            shadowElevation = elevation
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/** 5. OmniPreferenceRow: semantic >= 56dp interactive row with icon, title, explanation, optional status & trailing control. */
@Composable
fun OmniPreferenceRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    statusLabel: String? = null,
    statusState: OmniStatusState = OmniStatusState.Inactive,
    isExternalPanel: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalOmniColors.current
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = OmniSpacing.minRowHeight)
        .let { base ->
            if (onClick != null) {
                base.clickable(role = Role.Button, onClick = onClick)
            } else {
                base
            }
        }
        .padding(horizontal = OmniSpacing.md, vertical = OmniSpacing.sm)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(OmniShapes.control)
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: colors.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!statusLabel.isNullOrBlank()) {
                    OmniStatusChip(label = statusLabel, state = statusState)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (isExternalPanel) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Opens Android Settings",
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** 6. OmniStatusChip: semantic status badge with accessible contrast. */
@Composable
fun OmniStatusChip(
    label: String,
    state: OmniStatusState,
    modifier: Modifier = Modifier
) {
    val colors = LocalOmniColors.current
    val tone = when (state) {
        OmniStatusState.Active -> colors.success
        OmniStatusState.Inactive -> colors.textSecondary
        OmniStatusState.NeedsPermission -> colors.warning
        OmniStatusState.Unavailable -> colors.textTertiary
        OmniStatusState.Error -> colors.error
    }
    Box(
        modifier = modifier
            .clip(OmniShapes.pill)
            .background(tone.copy(alpha = 0.14f))
            .border(0.75.dp, tone.copy(alpha = 0.35f), OmniShapes.pill)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = tone,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** 7. OmniActionTile: accessible quick-action tile with optional external-panel indicator. */
@Composable
fun OmniActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    isExternalPanel: Boolean = false
) {
    val colors = LocalOmniColors.current
    val bg = when {
        !enabled -> colors.surface.copy(alpha = 0.55f)
        selected -> colors.surfaceSelected
        else -> colors.surfaceElevated
    }
    val borderColor = if (selected && enabled) colors.accentPrimary else colors.outline
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 76.dp),
        shape = OmniShapes.card,
        color = bg,
        border = BorderStroke(if (selected) 1.25.dp else 0.75.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OmniSpacing.sm, vertical = OmniSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        !enabled -> colors.textTertiary
                        selected -> colors.accentPrimary
                        else -> colors.textPrimary
                    },
                    modifier = Modifier.size(20.dp)
                )
                if (isExternalPanel) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Opens Android Settings",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = label,
                color = if (enabled) colors.textPrimary else colors.textTertiary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!sublabel.isNullOrBlank()) {
                Text(
                    text = sublabel,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 8. OmniEmptyState: helpful empty view with optional next-step button. */
@Composable
fun OmniEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LocalOmniColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(OmniSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = message,
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(OmniSpacing.xxs))
            Button(
                onClick = onAction,
                shape = OmniShapes.control,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentPrimary,
                    contentColor = LocalOmniTokens.current.colors.onAccent
                ),
                modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** 9. OmniPermissionCard: contextual permission explanation with status chip and grant action. */
@Composable
fun OmniPermissionCard(
    icon: ImageVector,
    title: String,
    explanation: String,
    actionLabel: String,
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier,
    statusLabel: String = "Permission needed",
    statusState: OmniStatusState = OmniStatusState.NeedsPermission
) {
    val colors = LocalOmniColors.current
    OmniCard(
        modifier = modifier,
        variant = OmniCardVariant.Elevated
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(OmniShapes.control)
                    .background(colors.warning.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.warning,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                OmniStatusChip(label = statusLabel, state = statusState)
            }
        }
        Spacer(Modifier.height(OmniSpacing.sm))
        Text(
            text = explanation,
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(OmniSpacing.sm))
        Button(
            onClick = onGrantClick,
            shape = OmniShapes.control,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accentPrimary,
                contentColor = LocalOmniTokens.current.colors.onAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = OmniSpacing.minTouchTarget)
        ) {
            Text(actionLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 10. OmniErrorBanner: concise actionable error notice with optional retry/dismiss. */
@Composable
fun OmniErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val colors = LocalOmniColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = OmniShapes.control,
        color = colors.error.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = OmniSpacing.sm, vertical = OmniSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                color = colors.textPrimary,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f)
            )
            if (!retryLabel.isNullOrBlank() && onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                ) {
                    Text(retryLabel, color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(OmniSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss error",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 11. OmniSliderRow: holds local draft value while dragging and commits only on release
 * so DataStore / Room writes never thrash on every pixel.
 */
@Composable
fun OmniSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    valueFormatter: (Float) -> String = { "${it.roundToInt()}" },
    subtitle: String? = null
) {
    val colors = LocalOmniColors.current
    var draft by remember(value) { mutableFloatStateOf(value) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OmniSpacing.md, vertical = OmniSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = valueFormatter(draft),
                color = colors.accentPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = draft.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { draft = it },
            onValueChangeFinished = { onCommit(draft) },
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = colors.accentPrimary,
                activeTrackColor = colors.accentPrimary,
                inactiveTrackColor = colors.outline
            ),
            modifier = Modifier.semantics { contentDescription = "$label ${valueFormatter(draft)}" }
        )
    }
}

/** 12. OmniSearchField: unified accessible search bar with clear & optional voice button. */
@Composable
fun OmniSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search…",
    onVoiceClick: (() -> Unit)? = null
) {
    val colors = LocalOmniColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = OmniSpacing.minTouchTarget),
        shape = OmniShapes.card,
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OmniSpacing.sm, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.textTertiary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(colors.accentPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(OmniSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (onVoiceClick != null) {
                IconButton(
                    onClick = onVoiceClick,
                    modifier = Modifier.size(OmniSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
