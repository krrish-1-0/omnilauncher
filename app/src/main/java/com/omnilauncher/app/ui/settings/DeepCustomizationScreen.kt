package com.omnilauncher.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.*
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniSegmentedControl
import com.omnilauncher.app.ui.transitions.PageTransitionType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * OmniLauncher Home & Layout customization screen.
 * - Slider ranges strictly aligned with `HomeGridPolicy` and responsive `LocalOmniLayoutPolicy`.
 * - Includes visual Page Transition picker (all 8 remade transitions), `showFocusPage` toggle,
 *   and live `Aa` typography preview for `fontScale`.
 * - All sliders commit on release via `OmniSliderRow` (zero DataStore thrashing).
 */
@Composable
fun DeepCustomizationScreen(
    settings: LauncherSettings,
    onApplySettings: (LauncherSettings) -> Unit,
    onReplayTour: () -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalOmniColors.current
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    var showResetDialog by remember { mutableStateOf(false) }

    val maxDockForDevice = if (layoutPolicy.isCompact) {
        HomeGridPolicy.MAX_DOCK_COMPACT
    } else {
        HomeGridPolicy.MAX_DOCK_EXPANDED
    }
    val clampedCols = HomeGridPolicy.clampColumns(settings.gridColumns)
    val clampedRows = HomeGridPolicy.clampRows(settings.gridRows)
    val clampedDock = HomeGridPolicy.clampDockSlots(settings.dockIconCount, layoutPolicy.isCompact)
    val clampedPages = HomeGridPolicy.pageCount(settings)
    val selectedTransition = PageTransitionType.fromName(settings.pageTransition)

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Home & Layout",
                subtitle = "Grid density, dock, transitions & typography",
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
            // 1. Home Grid & Icons
            item {
                OmniSectionHeader(title = "Home Grid & Icons")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = OmniSpacing.xs)) {
                    OmniSliderRow(
                        label = "Grid Columns",
                        value = clampedCols.toFloat(),
                        valueRange = HomeGridPolicy.MIN_COLUMNS.toFloat()..HomeGridPolicy.MAX_COLUMNS_EXPANDED.toFloat(),
                        steps = (HomeGridPolicy.MAX_COLUMNS_EXPANDED - HomeGridPolicy.MIN_COLUMNS - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.roundToInt()} cols" },
                        onCommit = {
                            onApplySettings(settings.copy(gridColumns = HomeGridPolicy.clampColumns(it.roundToInt())))
                        }
                    )
                    OmniSliderRow(
                        label = "Grid Rows",
                        value = clampedRows.toFloat(),
                        valueRange = HomeGridPolicy.MIN_ROWS.toFloat()..HomeGridPolicy.MAX_ROWS_EXPANDED.toFloat(),
                        steps = (HomeGridPolicy.MAX_ROWS_EXPANDED - HomeGridPolicy.MIN_ROWS - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.roundToInt()} rows" },
                        onCommit = {
                            onApplySettings(settings.copy(gridRows = HomeGridPolicy.clampRows(it.roundToInt())))
                        }
                    )
                    if (layoutPolicy.isCompact && clampedCols > layoutPolicy.maxGridColumns) {
                        Text(
                            text = "Compact screen caps visible columns at ${layoutPolicy.maxGridColumns} to keep touch targets comfortable.",
                            color = colors.textTertiary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = OmniSpacing.md, vertical = 2.dp)
                        )
                    }
                    OmniSliderRow(
                        label = "Icon Size",
                        value = settings.iconSizeScale.coerceIn(0.75f, 1.25f),
                        valueRange = 0.75f..1.25f,
                        valueFormatter = { "${(it * 100).roundToInt()}%" },
                        onCommit = { onApplySettings(settings.copy(iconSizeScale = it)) }
                    )
                    OmniSliderRow(
                        label = "Icon Corner Radius",
                        value = settings.iconCornerRadiusDp.toFloat().coerceIn(4f, 28f),
                        valueRange = 4f..28f,
                        valueFormatter = { "${it.roundToInt()} dp" },
                        onCommit = { onApplySettings(settings.copy(iconCornerRadiusDp = it.roundToInt())) }
                    )
                    OmniSliderRow(
                        label = "Wallpaper Dimming",
                        value = settings.wallpaperDimAlpha.coerceIn(0f, 0.75f),
                        valueRange = 0f..0.75f,
                        valueFormatter = { "${(it * 100).roundToInt()}%" },
                        onCommit = { onApplySettings(settings.copy(wallpaperDimAlpha = it)) }
                    )
                }
            }

            // 2. Dock & Pages
            item {
                OmniSectionHeader(title = "Dock & Pages")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = OmniSpacing.xs)) {
                    OmniSliderRow(
                        label = "Dock App Slots",
                        value = clampedDock.toFloat(),
                        valueRange = HomeGridPolicy.MIN_DOCK.toFloat()..maxDockForDevice.toFloat(),
                        steps = (maxDockForDevice - HomeGridPolicy.MIN_DOCK - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.roundToInt()} apps" },
                        onCommit = {
                            onApplySettings(
                                settings.copy(
                                    dockIconCount = HomeGridPolicy.clampDockSlots(it.roundToInt(), layoutPolicy.isCompact)
                                )
                            )
                        }
                    )
                    OmniSliderRow(
                        label = "Home Pages",
                        value = clampedPages.toFloat(),
                        valueRange = HomeGridPolicy.MIN_PAGES.toFloat()..HomeGridPolicy.MAX_PAGES.toFloat(),
                        steps = (HomeGridPolicy.MAX_PAGES - HomeGridPolicy.MIN_PAGES - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.roundToInt()} page${if (it.roundToInt() == 1) "" else "s"}" },
                        onCommit = {
                            onApplySettings(settings.copy(homePageCount = HomeGridPolicy.pageCount(it.roundToInt())))
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.SpaceDashboard,
                        title = "Show Focus Hub Page",
                        subtitle = "Keep Focus Hub on the leftmost page of your Home pager",
                        trailing = {
                            Switch(
                                checked = settings.showFocusPage,
                                onCheckedChange = { onApplySettings(settings.copy(showFocusPage = it)) }
                            )
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.AddToHomeScreen,
                        title = "Show \"Add Apps\" Button on Empty Home",
                        subtitle = "Keep off for a clean wallpaper; long-press Home or enter Edit Grid anytime",
                        trailing = {
                            Switch(
                                checked = settings.showHomeAddButton,
                                onCheckedChange = { onApplySettings(settings.copy(showHomeAddButton = it)) }
                            )
                        }
                    )
                }
            }

            // 3. Motion, Page Transitions, Typography & Edge Wheel
            item {
                OmniSectionHeader(title = "Motion & Typography")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = OmniSpacing.xs)) {
                    Column(modifier = Modifier.padding(horizontal = OmniSpacing.md, vertical = OmniSpacing.xs)) {
                        Text(
                            text = "Home Page Transition",
                            color = colors.textPrimary,
                            fontSize = tokens.typography.bodyLarge.fontSize,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = selectedTransition.description,
                            color = colors.textSecondary,
                            fontSize = tokens.typography.bodyMedium.fontSize
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(PageTransitionType.entries, key = { it.name }) { transition ->
                                OmniFilterChip(
                                    label = transition.displayName,
                                    selected = selectedTransition == transition,
                                    onClick = { onApplySettings(settings.copy(pageTransition = transition.name)) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.divider)
                    OmniSliderRow(
                        label = "Animation Speed",
                        value = settings.animationSpeedMultiplier.coerceIn(0.5f, 1.8f),
                        valueRange = 0.5f..1.8f,
                        valueFormatter = { String.format(Locale.US, "%.1fx", it) },
                        onCommit = { onApplySettings(settings.copy(animationSpeedMultiplier = it)) }
                    )
                    OmniSliderRow(
                        label = "Label & UI Text Scale",
                        value = settings.fontScale.coerceIn(0.85f, 1.25f),
                        valueRange = 0.85f..1.25f,
                        valueFormatter = { "${(it * 100).roundToInt()}%" },
                        onCommit = { onApplySettings(settings.copy(fontScale = it)) }
                    )
                    // Live typography preview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OmniSpacing.md, vertical = OmniSpacing.xs)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Aa",
                            color = colors.accentPrimary,
                            fontSize = (22f * settings.fontScale.coerceIn(0.85f, 1.25f)).sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview App Label",
                                color = colors.textPrimary,
                                fontSize = tokens.typography.bodyLarge.fontSize,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Scales alongside your Android system font size",
                                color = colors.textSecondary,
                                fontSize = tokens.typography.bodyMedium.fontSize
                            )
                        }
                    }

                    HorizontalDivider(color = colors.divider)
                    Column(modifier = Modifier.padding(OmniSpacing.md)) {
                        Text(
                            text = "Edge Radial Wheel",
                            color = colors.textPrimary,
                            fontSize = tokens.typography.bodyLarge.fontSize,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(OmniSpacing.xs))
                        OmniSegmentedControl(
                            options = listOf("OFF" to "Off", "LEFT" to "Left", "RIGHT" to "Right"),
                            selectedOption = settings.edgeWheelSide.uppercase().let {
                                if (it in setOf("OFF", "LEFT", "RIGHT")) it else "OFF"
                            },
                            onSelect = { side -> onApplySettings(settings.copy(edgeWheelSide = side)) }
                        )
                    }
                }
            }

            // 4. Tour & Reset
            item {
                OmniSectionHeader(title = "Recovery & Onboarding")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    OmniPreferenceRow(
                        icon = Icons.Rounded.HelpOutline,
                        title = "Replay Guided Tour",
                        subtitle = "Walk through OmniLauncher's core screens",
                        onClick = onReplayTour
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Reset Layout Settings",
                        subtitle = "Restore default grid, dock, and visual settings (keeps installed apps)",
                        iconTint = colors.error,
                        onClick = { showResetDialog = true }
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset settings to defaults?") },
            text = { Text("This resets grid size, dock count, and appearance preferences to defaults. Your apps will not be uninstalled.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetDefaults()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
