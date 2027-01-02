package com.omnilauncher.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.BuildConfig
import com.omnilauncher.app.core.launcher.BuiltInIconPack
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.ui.design.*

/**
 * Reference-matched OmniLauncher Settings Screen:
 * - Live wallpaper visible behind a subtle mineral readability scrim.
 * - Grouped frosted-glass rounded cards: APPEARANCE, EXPERIENCE, PRIVACY & FOCUS, SYSTEM.
 * - Optional collapsible registry-backed search bar for power users.
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenIconStudio: () -> Unit,
    onOpenCustomThemeCreator: () -> Unit,
    onOpenDeepCustomization: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onOpenWellbeing: () -> Unit,
    onOpenWallpaperStudio: () -> Unit,
    onOpenGestureStudio: () -> Unit,
    onReplayTour: () -> Unit,
    onOpenHiddenSpace: () -> Unit,
    onOpenBackup: () -> Unit,
    onBack: () -> Unit,
    onOpenFeatureGuide: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    themeCatalogCount: Int = 0,
    activeTheme: ThemePackConfig = ThemePackConfig.default()
) {
    val tokens = LocalOmniTokens.current
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val searchResults = remember(searchQuery, settings) {
        if (searchQuery.isBlank()) emptyList() else SettingsRegistry.search(searchQuery, settings)
    }

    val clampedCols = HomeGridPolicy.clampColumns(settings.gridColumns)
    val clampedRows = HomeGridPolicy.clampRows(settings.gridRows)

    val modeBadge = when (settings.darkThemeMode.uppercase()) {
        "LIGHT" -> "Light"
        "DARK" -> "Dark"
        else -> "Adaptive"
    }

    val iconPackBadge = BuiltInIconPack.fromId(settings.activeIconPackId)?.displayName ?: "Custom"
    val perfBadge = LauncherPreferences.performanceModeLabel(settings.performanceMode)

    fun navigateForRoute(route: String) {
        when (route) {
            SettingsRegistry.ROUTE_THEME_HUB -> onOpenThemeHub()
            SettingsRegistry.ROUTE_THEME_CREATOR -> onOpenCustomThemeCreator()
            SettingsRegistry.ROUTE_WALLPAPER -> onOpenWallpaperStudio()
            SettingsRegistry.ROUTE_ICON_STUDIO -> onOpenIconStudio()
            SettingsRegistry.ROUTE_DEEP_CUSTOMIZATION -> onOpenDeepCustomization()
            SettingsRegistry.ROUTE_GESTURES -> onOpenGestureStudio()
            SettingsRegistry.ROUTE_QUICK_CONTROLS -> onOpenQuickControls()
            SettingsRegistry.ROUTE_WELLBEING -> onOpenWellbeing()
            SettingsRegistry.ROUTE_HIDDEN_SPACE -> onOpenHiddenSpace()
            SettingsRegistry.ROUTE_BACKUP -> onOpenBackup()
            else -> searchQuery = ""
        }
    }

    val backdropGradient = if (tokens.colors.isDark) {
        listOf(
            Color.Black.copy(alpha = 0.22f),
            Color(0xFF1A2529).copy(alpha = 0.44f),
            Color(0xFF121C20).copy(alpha = 0.72f)
        )
    } else {
        listOf(
            tokens.colors.canvas.copy(alpha = 0.78f),
            tokens.colors.canvas.copy(alpha = 0.88f),
            tokens.colors.canvasElevated.copy(alpha = 0.94f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropGradient))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Header: Back arrow, large Settings title + OmniLauncher subtitle
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.offset(x = (-10).dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.colors.textPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                showSearch = !showSearch
                                if (!showSearch) searchQuery = ""
                            }
                        ) {
                            Icon(
                                imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search settings",
                                tint = tokens.colors.textPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Settings",
                        color = tokens.colors.textPrimary,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = (-0.6).sp,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Loom · v${BuildConfig.VERSION_NAME}",
                        color = tokens.colors.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // Optional collapsible search field
            item {
                AnimatedVisibility(visible = showSearch) {
                    OmniSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClear = { searchQuery = "" },
                        placeholder = "Search settings, themes, gestures…"
                    )
                }
            }

            if (showSearch && searchQuery.isNotBlank()) {
                if (searchResults.isEmpty()) {
                    item {
                        OmniEmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = "No matching settings",
                            message = "Try searching for theme, icon, grid, gesture, focus, or backup.",
                            actionLabel = "Clear search",
                            onAction = { searchQuery = "" }
                        )
                    }
                } else {
                    item {
                        GlassSettingsGroupCard {
                            searchResults.forEachIndexed { index, entry ->
                                GlassSettingsRow(
                                    icon = iconForSettingsGroup(entry.group.name),
                                    title = entry.title,
                                    trailingBadge = entry.statusProvider(settings),
                                    onClick = { navigateForRoute(entry.route) }
                                )
                                if (index < searchResults.lastIndex) {
                                    GlassSettingsDivider()
                                }
                            }
                        }
                    }
                }
            } else {
                // HOW LOOM WORKS — INTERACTIVE FEATURE GUIDE
                item {
                    GlassSettingsSection(title = "START HERE") {
                        GlassSettingsRow(
                            icon = Icons.Rounded.AutoStories,
                            title = "How Loom Works (Feature Guide)",
                            trailingBadge = "10 Guides",
                            onClick = onOpenFeatureGuide
                        )
                    }
                }

                // APPEARANCE
                item {
                    GlassSettingsSection(title = "APPEARANCE") {
                        GlassSettingsRow(
                            icon = Icons.Rounded.Palette,
                            title = "Theme & Wallpaper Studio",
                            trailingBadge = modeBadge,
                            onClick = onOpenThemeHub
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.Apps,
                            title = "Icon Pack Studio",
                            trailingBadge = iconPackBadge,
                            onClick = onOpenIconStudio
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.GridView,
                            title = "Grid, Dock & Typography",
                            trailingBadge = "${clampedCols}×${clampedRows}",
                            onClick = onOpenDeepCustomization
                        )
                    }
                }

                // EXPERIENCE
                item {
                    GlassSettingsSection(title = "EXPERIENCE") {
                        GlassSettingsRow(
                            icon = Icons.Rounded.TouchApp,
                            title = "Gestures & Transitions",
                            onClick = onOpenGestureStudio
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.Category,
                            title = "App Drawer Categories",
                            onClick = onOpenDeepCustomization
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.Search,
                            title = "Universal Search",
                            onClick = onOpenQuickControls
                        )
                    }
                }

                // PRIVACY & FOCUS
                item {
                    GlassSettingsSection(title = "PRIVACY & FOCUS") {
                        GlassSettingsRow(
                            icon = Icons.Rounded.Adjust,
                            title = "Focus Hub",
                            trailingBadge = if (settings.focusModeEnabled) "Active" else null,
                            onClick = onOpenWellbeing
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Hidden Space",
                            trailingBadge = "Biometric",
                            onClick = onOpenHiddenSpace
                        )
                    }
                }

                // SYSTEM
                item {
                    GlassSettingsSection(title = "SYSTEM") {
                        GlassSettingsRow(
                            icon = Icons.Rounded.Storage,
                            title = "Local Backups & Restore",
                            onClick = onOpenBackup
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility & Motion",
                            trailingBadge = if (settings.reducedMotionEnabled) "Reduced" else null,
                            onClick = {
                                onUpdateSettings(
                                    settings.copy(reducedMotionEnabled = !settings.reducedMotionEnabled)
                                )
                            }
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.Speed,
                            title = "Performance Mode",
                            trailingBadge = perfBadge,
                            onClick = {
                                val next = when (settings.performanceMode.uppercase()) {
                                    "ECO" -> "BALANCED"
                                    "BALANCED" -> "HIGH_REFRESH"
                                    else -> "ECO"
                                }
                                onUpdateSettings(settings.copy(performanceMode = next))
                            }
                        )
                        GlassSettingsDivider()
                        GlassSettingsRow(
                            icon = Icons.Rounded.SystemUpdate,
                            title = "Check for Updates",
                            trailingBadge = if (themeCatalogCount > 0) "$themeCatalogCount themes" else null,
                            onClick = onCheckForUpdates
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalOmniTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            color = tokens.colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp,
            modifier = Modifier
                .padding(start = 6.dp)
                .semantics { heading() }
        )
        GlassSettingsGroupCard(content = content)
    }
}

@Composable
private fun GlassSettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .omniGlassSurface(
                shape = RoundedCornerShape(20.dp),
                strong = false,
                borderWidth = 0.9.dp
            ),
        content = content
    )
}

@Composable
private fun GlassSettingsRow(
    icon: ImageVector,
    title: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.colors.textPrimary.copy(alpha = 0.88f),
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = title,
            color = tokens.colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingBadge.isNullOrBlank()) {
            Text(
                text = trailingBadge,
                color = tokens.colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tokens.colors.textTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun GlassSettingsDivider() {
    val tokens = LocalOmniTokens.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.7.dp,
        color = tokens.colors.divider
    )
}

private fun iconForSettingsGroup(group: String): ImageVector = when (group.uppercase()) {
    "APPEARANCE" -> Icons.Rounded.Palette
    "LAYOUT", "HOME" -> Icons.Rounded.GridView
    "GESTURES" -> Icons.Rounded.TouchApp
    "FOCUS", "WELLBEING" -> Icons.Rounded.Adjust
    "PRIVACY" -> Icons.Rounded.VisibilityOff
    "BACKUP" -> Icons.Rounded.Storage
    else -> Icons.Rounded.Tune
}
