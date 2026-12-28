package com.omnilauncher.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.AccentColorPickerSection
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniIconButton

/**
 * One Omni v6 Home Screen Control Sheet (opened by long-pressing empty Home space).
 * - Lets each Home screen page choose its own layout mode:
 *   Custom Grid, All Apps (No Folders), Folders, Smart Categories, or Phone Categories.
 * - Includes toggle for showing/hiding the "Add Apps" button on empty Home pages.
 * - Uses HomeGridPolicy for authoritative 1..6 page bounds and 48dp minimum touch targets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeLongPressMenuSheet(
    pageIndex: Int,
    homePageCount: Int,
    settings: LauncherSettings,
    isEditMode: Boolean,
    onDismiss: () -> Unit,
    onSetHomePageCount: (Int) -> Boolean,
    onSelectHomePage: (Int) -> Unit,
    onSetHomeLayoutMode: (String) -> Unit,
    onSetPageLayoutMode: (String) -> Unit = onSetHomeLayoutMode,
    onSetShowHomeAddButton: (Boolean) -> Unit = {},
    onSelectAccentColor: (String) -> Unit = {},
    onToggleEditMode: () -> Unit,
    onManagePageApps: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenIconStudio: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentPageMode = settings.layoutModeForPage(pageIndex)
    var reductionWarning by remember { mutableStateOf<String?>(null) }

    val layoutOptions = remember {
        listOf(
            LauncherPreferences.PAGE_MODE_CLASSIC to "Custom Grid",
            LauncherPreferences.PAGE_MODE_ALL_APPS to "All Apps (No Folders)",
            LauncherPreferences.PAGE_MODE_FOLDERS to "Folders",
            LauncherPreferences.PAGE_MODE_SMART_CATEGORIES to "Smart Categories",
            LauncherPreferences.PAGE_MODE_PHONE_CATEGORIES to "Phone Categories"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.colors.surfaceSolid,
        contentColor = tokens.colors.textPrimary,
        shape = tokens.radii.bottomSheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Home Screen · Page ${pageIndex + 1}",
                style = tokens.typography.headlineSmall,
                color = tokens.colors.textPrimary
            )

            // Instant Accent Color & Tonal Palette Switcher
            AccentColorPickerSection(
                selectedHex = settings.accentColorHex,
                onSelectHex = onSelectAccentColor,
                showTokenPreview = false
            )

            // 1. Per-Page Layout Mode Selector (all 5 modes available per Home page)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "LAYOUT FOR PAGE ${pageIndex + 1}",
                    style = tokens.typography.labelMedium,
                    color = tokens.colors.textSecondary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(layoutOptions, key = { it.first }) { (modeKey, modeLabel) ->
                        OmniFilterChip(
                            label = modeLabel,
                            selected = currentPageMode == modeKey,
                            onClick = { onSetPageLayoutMode(modeKey) }
                        )
                    }
                }
            }

            // 2. Authoritative Multi-Page Manager (1..6 via HomeGridPolicy)
            Surface(
                shape = tokens.radii.card,
                color = tokens.colors.surfaceRaised,
                border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Home Pages ($homePageCount)",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary
                            )
                            Text(
                                text = "Viewing page ${pageIndex + 1} of $homePageCount",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OmniIconButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = "Remove a home page",
                                enabled = homePageCount > HomeGridPolicy.MIN_PAGES,
                                tonal = true,
                                onClick = {
                                    val next = HomeGridPolicy.pageCount(homePageCount - 1)
                                    val applied = onSetHomePageCount(next)
                                    if (applied) {
                                        reductionWarning = null
                                        if (pageIndex >= next) onSelectHomePage(next - 1)
                                    } else {
                                        reductionWarning = "Move or remove items on page $homePageCount before reducing page count."
                                    }
                                }
                            )
                            Text(
                                text = "$homePageCount",
                                style = tokens.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.colors.accent,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            OmniIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Add a home page",
                                enabled = homePageCount < HomeGridPolicy.MAX_PAGES,
                                tint = tokens.colors.accent,
                                tonal = true,
                                onClick = {
                                    reductionWarning = null
                                    val next = HomeGridPolicy.pageCount(homePageCount + 1)
                                    if (onSetHomePageCount(next)) {
                                        onSelectHomePage(next - 1)
                                    }
                                }
                            )
                        }
                    }
                    reductionWarning?.let { warning ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = warning,
                            style = tokens.typography.bodyMedium,
                            color = tokens.colors.warning
                        )
                    }
                }
            }

            // 3. Toggle visibility of "Add Apps" button on empty Home pages
            Surface(
                shape = tokens.radii.card,
                color = tokens.colors.surfaceRaised,
                border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show \"Add Apps\" on Home",
                            style = tokens.typography.titleMedium,
                            color = tokens.colors.textPrimary
                        )
                        Text(
                            text = "Keep off for a clean wallpaper; use Edit Grid or Page Apps anytime",
                            style = tokens.typography.bodyMedium,
                            color = tokens.colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.showHomeAddButton,
                        onCheckedChange = onSetShowHomeAddButton
                    )
                }
            }

            // 4. Action Grid (all tiles >= 64dp height)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetActionTile(
                    icon = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.DashboardCustomize,
                    label = if (isEditMode) "Done Editing" else "Edit Grid",
                    accent = tokens.colors.accent,
                    onClick = { onToggleEditMode(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.AutoMirrored.Rounded.AddToHomeScreen,
                    label = "Page Apps",
                    accent = tokens.colors.accent,
                    onClick = { onDismiss(); onManagePageApps() },
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Widgets,
                    label = "Widgets",
                    accent = tokens.colors.accentSecondary,
                    onClick = { onDismiss(); onAddWidget() },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetActionTile(
                    icon = Icons.Rounded.Palette,
                    label = "Themes",
                    accent = tokens.colors.accent,
                    onClick = { onDismiss(); onOpenThemeHub() },
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Apps,
                    label = "Icons",
                    accent = tokens.colors.accentSecondary,
                    onClick = { onDismiss(); onOpenIconStudio() },
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Bolt,
                    label = "Controls",
                    accent = tokens.colors.warning,
                    onClick = { onDismiss(); onOpenQuickControls() },
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    accent = tokens.colors.textPrimary,
                    onClick = { onDismiss(); onOpenSettings() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SheetActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Surface(
        onClick = onClick,
        shape = tokens.radii.control,
        color = tokens.colors.surfaceRaised,
        border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
        modifier = modifier
            .heightIn(min = 68.dp)
            .semantics { contentDescription = label }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = tokens.typography.labelMedium,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
