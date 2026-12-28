package com.omnilauncher.app.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.BuildConfig
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.AccentColorPickerSection
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.rememberThemeThumbnail
import com.omnilauncher.app.ui.design.*
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniSegmentedControl

/**
 * OmniLauncher v6 Settings landing page.
 * - Active Theme hero card with static cached thumbnail.
 * - Registry-backed ranked token-prefix search (`SettingsRegistry.search`) with direct routing.
 * - Honest visual quality budget labels (`Battery saver` / `Balanced` / `High motion`).
 * - Policy-aligned grid/dock/pages summaries and Focus Hub visibility toggle.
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
    onCheckForUpdates: () -> Unit = {},
    themeCatalogCount: Int = 0,
    activeTheme: ThemePackConfig = ThemePackConfig.default()
) {
    val context = LocalContext.current
    val colors = LocalOmniColors.current
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    var searchQuery by remember { mutableStateOf("") }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    val searchResults = remember(searchQuery, settings) {
        if (searchQuery.isBlank()) emptyList() else SettingsRegistry.search(searchQuery, settings)
    }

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

    val themeCountText = if (themeCatalogCount > 0) {
        "$themeCatalogCount catalog themes, cached previews & custom imports"
    } else {
        "Browse bundled, imported & custom themes"
    }

    val clampedCols = HomeGridPolicy.clampColumns(settings.gridColumns)
    val clampedRows = HomeGridPolicy.clampRows(settings.gridRows)
    val clampedDock = HomeGridPolicy.clampDockSlots(settings.dockIconCount, layoutPolicy.isCompact)
    val clampedPages = HomeGridPolicy.pageCount(settings)

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Settings",
                subtitle = "OmniLauncher ${BuildConfig.VERSION_NAME}",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = OmniSpacing.md),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            item {
                OmniSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClear = { searchQuery = "" },
                    placeholder = "Search settings, grid, themes, motion…"
                )
            }

            feedbackError?.let { err ->
                item {
                    OmniErrorBanner(
                        message = err,
                        onDismiss = { feedbackError = null }
                    )
                }
            }

            // Registry-backed search mode
            if (searchQuery.isNotBlank()) {
                if (searchResults.isEmpty()) {
                    item {
                        OmniEmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = "No matching settings",
                            message = "Try searching for grid, theme, wallpaper, motion, backup, or focus.",
                            actionLabel = "Clear search",
                            onAction = { searchQuery = "" }
                        )
                    }
                } else {
                    item {
                        OmniSectionHeader(title = "${searchResults.size} matching setting${if (searchResults.size == 1) "" else "s"}")
                    }
                    items(searchResults, key = { it.id }) { entry ->
                        OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                            OmniPreferenceRow(
                                icon = iconForSettingsGroup(entry.group),
                                title = entry.title,
                                subtitle = entry.summary,
                                statusLabel = entry.statusProvider(settings),
                                statusState = OmniStatusState.Inactive,
                                onClick = {
                                    when (entry.id) {
                                        "accessibility.reduced_motion" -> onUpdateSettings(
                                            settings.copy(reducedMotionEnabled = !settings.reducedMotionEnabled)
                                        )
                                        "home.show_focus_page" -> onUpdateSettings(
                                            settings.copy(showFocusPage = !settings.showFocusPage)
                                        )
                                        "appearance.interface_mode" -> {
                                            val next = when (settings.darkThemeMode.uppercase()) {
                                                "DARK" -> "LIGHT"
                                                "LIGHT" -> "SYSTEM"
                                                else -> "DARK"
                                            }
                                            onUpdateSettings(settings.copy(darkThemeMode = next))
                                        }
                                        "performance.mode" -> {
                                            val next = when (settings.performanceMode.uppercase()) {
                                                "ECO" -> "BALANCED"
                                                "BALANCED" -> "HIGH_REFRESH"
                                                else -> "ECO"
                                            }
                                            onUpdateSettings(settings.copy(performanceMode = next))
                                        }
                                        else -> navigateForRoute(entry.route)
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // Active Theme Hero Card
                item {
                    ActiveThemeHeroCard(
                        theme = activeTheme,
                        interfaceMode = settings.darkThemeMode,
                        onOpenThemeHub = onOpenThemeHub,
                        onOpenWallpaperStudio = onOpenWallpaperStudio
                    )
                }

                // 1. Home & Layout
                item {
                    OmniSectionHeader(title = "Home & Layout")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.GridView,
                            title = "Home Grid, Dock & Pages",
                            subtitle = "${clampedCols}×${clampedRows} grid · $clampedDock dock · $clampedPages page${if (clampedPages == 1) "" else "s"}",
                            onClick = onOpenDeepCustomization
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.SpaceDashboard,
                            title = "Show Focus Hub Page",
                            subtitle = "Place Focus Hub to the left of your first Home page",
                            trailing = {
                                Switch(
                                    checked = settings.showFocusPage,
                                    onCheckedChange = { onUpdateSettings(settings.copy(showFocusPage = it)) }
                                )
                            }
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.TextFields,
                            title = "Hide App Labels",
                            subtitle = "Show icons only on the Home screen",
                            trailing = {
                                Switch(
                                    checked = settings.hideIconLabels,
                                    onCheckedChange = { onUpdateSettings(settings.copy(hideIconLabels = it)) }
                                )
                            }
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Home,
                            title = "Default Home App",
                            subtitle = "Open Android settings to set OmniLauncher as your default launcher",
                            isExternalPanel = true,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_HOME_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    feedbackError = "Unable to open Android Default Home App settings."
                                }
                            }
                        )
                    }
                }

                // 2. Appearance
                item {
                    OmniSectionHeader(title = "Appearance")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        AccentColorPickerSection(
                            selectedHex = settings.accentColorHex,
                            onSelectHex = { hex ->
                                onUpdateSettings(settings.copy(accentColorHex = hex, dynamicMaterialYou = false))
                            },
                            showTokenPreview = true,
                            modifier = Modifier.padding(OmniSpacing.md)
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Palette,
                            title = "Theme Hub",
                            subtitle = themeCountText,
                            onClick = onOpenThemeHub
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Brush,
                            title = "Custom Theme Creator",
                            subtitle = "Build a custom palette, background, icons, and typography",
                            onClick = onOpenCustomThemeCreator
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Wallpaper,
                            title = "Wallpaper Studio",
                            subtitle = "Procedural wallpapers, system palette extraction & Home/Lock targets",
                            onClick = onOpenWallpaperStudio
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Category,
                            title = "Icon Pack Studio",
                            subtitle = "Built-in icon styles, external icon packs & mask shapes",
                            onClick = onOpenIconStudio
                        )
                        HorizontalDivider(color = colors.divider)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(OmniSpacing.md)
                        ) {
                            Text(
                                text = "Interface Mode",
                                color = colors.textPrimary,
                                fontSize = tokens.typography.bodyLarge.fontSize,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Controls launcher chrome independently from theme artwork",
                                color = colors.textSecondary,
                                fontSize = tokens.typography.bodyMedium.fontSize
                            )
                            Spacer(Modifier.height(OmniSpacing.xs))
                            OmniSegmentedControl(
                                options = listOf("DARK" to "Dark", "LIGHT" to "Light", "SYSTEM" to "System"),
                                selectedOption = settings.darkThemeMode.uppercase().let {
                                    if (it in setOf("DARK", "LIGHT", "SYSTEM")) it else "DARK"
                                },
                                onSelect = { mode -> onUpdateSettings(settings.copy(darkThemeMode = mode)) }
                            )
                        }
                    }
                }

                // 3. Navigation, Focus & Controls
                item {
                    OmniSectionHeader(title = "Navigation, Focus & Controls")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Gesture,
                            title = "Gestures & Navigation",
                            subtitle = "Swipe down, double-tap lock, edge wheel (${settings.edgeWheelSide.lowercase()})",
                            onClick = onOpenGestureStudio
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Tune,
                            title = "Quick Control Deck",
                            subtitle = "Flashlight, volume sliders, Android system panels & read-only telemetry",
                            onClick = onOpenQuickControls
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Insights,
                            title = "Digital Wellbeing & Focus",
                            subtitle = "Usage Access summary, Focus Mode visual dimming & monochrome icons",
                            onClick = onOpenWellbeing
                        )
                    }
                }

                // 4. Privacy & Security
                item {
                    OmniSectionHeader(title = "Privacy & Security")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Lock,
                            title = "Hidden Space",
                            subtitle = "Biometric-protected vault for apps hidden from OmniLauncher views",
                            onClick = onOpenHiddenSpace
                        )
                    }
                }

                // 5. Network & VPN (Honest Not Configured status)
                item {
                    OmniSectionHeader(title = "Network & VPN")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.VpnKey,
                            title = "VPN Tunnel",
                            subtitle = "Not configured — OmniLauncher does not include a built-in VPN server or tunnel service.",
                            statusLabel = "Not configured",
                            statusState = OmniStatusState.Unavailable
                        )
                    }
                }

                // 6. Performance & Accessibility
                item {
                    OmniSectionHeader(title = "Performance & Accessibility")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(OmniSpacing.md)
                        ) {
                            Text(
                                text = "Visual Quality & Motion Budget",
                                color = colors.textPrimary,
                                fontSize = tokens.typography.bodyLarge.fontSize,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Controls blur and ambient shader complexity (Android manages display refresh rate)",
                                color = colors.textSecondary,
                                fontSize = tokens.typography.bodyMedium.fontSize
                            )
                            Spacer(Modifier.height(OmniSpacing.xs))
                            OmniSegmentedControl(
                                options = listOf(
                                    "ECO" to LauncherPreferences.performanceModeLabel("ECO"),
                                    "BALANCED" to LauncherPreferences.performanceModeLabel("BALANCED"),
                                    "HIGH_REFRESH" to LauncherPreferences.performanceModeLabel("HIGH_REFRESH")
                                ),
                                selectedOption = settings.performanceMode.uppercase().let {
                                    if (it in setOf("ECO", "BALANCED", "HIGH_REFRESH")) it else "BALANCED"
                                },
                                onSelect = { mode -> onUpdateSettings(settings.copy(performanceMode = mode)) }
                            )
                        }
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.MotionPhotosOff,
                            title = "Reduced Motion",
                            subtitle = "Disables gyro parallax, press bounce, and continuous ambient animations",
                            trailing = {
                                Switch(
                                    checked = settings.reducedMotionEnabled,
                                    onCheckedChange = { onUpdateSettings(settings.copy(reducedMotionEnabled = it)) }
                                )
                            }
                        )
                    }
                }

                // 7. Backup & Restore
                item {
                    OmniSectionHeader(title = "Backup & Restore")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Backup,
                            title = "Backup & Restore",
                            subtitle = "Export or validate & restore settings, layout, folders, favorites, and icons",
                            onClick = onOpenBackup
                        )
                    }
                }

                // 8. About & Diagnostics
                item {
                    OmniSectionHeader(title = "About & Diagnostics")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                        OmniPreferenceRow(
                            icon = Icons.Rounded.SystemUpdate,
                            title = "Check for Updates",
                            subtitle = "Fetch latest GitHub Releases APK and install in-app",
                            onClick = onCheckForUpdates
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.HelpOutline,
                            title = "Replay Guided Tour",
                            subtitle = "Walk through OmniLauncher's main spaces and gestures",
                            onClick = onReplayTour
                        )
                        HorizontalDivider(color = colors.divider)
                        OmniPreferenceRow(
                            icon = Icons.Rounded.Info,
                            title = "Version & Platform",
                            subtitle = "OmniLauncher ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}, Android ${Build.VERSION.RELEASE})"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveThemeHeroCard(
    theme: ThemePackConfig,
    interfaceMode: String,
    onOpenThemeHub: () -> Unit,
    onOpenWallpaperStudio: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val bitmap by rememberThemeThumbnail(theme)
    val modeLabel = when (interfaceMode.uppercase()) {
        "LIGHT" -> "Light chrome"
        "SYSTEM" -> "System chrome"
        else -> "Dark chrome"
    }

    OmniCard(variant = OmniCardVariant.Elevated) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                theme.colors.backgroundColor,
                                theme.colors.primaryAccentColor.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .border(1.dp, tokens.colors.outlineSubtle, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenThemeHub)
            ) {
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "${theme.name} thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(theme.colors.primaryAccentColor)
                            .border(0.7.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(theme.colors.secondaryAccentColor)
                            .border(0.7.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "ACTIVE ATELIER",
                    color = tokens.colors.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = theme.name,
                    color = tokens.colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${theme.category.lowercase().replaceFirstChar { it.uppercase() }} · $modeLabel",
                    color = tokens.colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(OmniSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
        ) {
            OmniButton(
                label = "Theme Hub",
                onClick = onOpenThemeHub,
                style = OmniButtonStyle.PRIMARY,
                icon = Icons.Rounded.Palette,
                modifier = Modifier.weight(1f)
            )
            OmniButton(
                label = "Wallpaper",
                onClick = onOpenWallpaperStudio,
                style = OmniButtonStyle.SECONDARY,
                icon = Icons.Rounded.Wallpaper,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun iconForSettingsGroup(group: SettingsGroup): ImageVector = when (group) {
    SettingsGroup.APPEARANCE -> Icons.Rounded.Palette
    SettingsGroup.HOME -> Icons.Rounded.GridView
    SettingsGroup.GESTURES -> Icons.Rounded.Gesture
    SettingsGroup.FOCUS -> Icons.Rounded.Insights
    SettingsGroup.PRIVACY -> Icons.Rounded.Lock
    SettingsGroup.ACCESSIBILITY -> Icons.Rounded.AccessibilityNew
    SettingsGroup.PERFORMANCE -> Icons.Rounded.Speed
    SettingsGroup.DATA -> Icons.Rounded.Backup
}
