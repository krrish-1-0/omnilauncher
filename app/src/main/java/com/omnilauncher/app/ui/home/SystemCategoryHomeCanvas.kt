package com.omnilauncher.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.LocalOmniLayoutPolicy
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale

/**
 * Unified vertically scrollable Home Page Canvas supporting per-page layout modes:
 * - ALL_APPS: Every visible app directly on the Home page without folders (smooth vertical scroll).
 * - FOLDERS: Custom folders + auto-grouped category folders with 2x2 direct-launch previews.
 * - SMART_CATEGORIES: OmniLauncher's on-device Smart Categories.
 * - PHONE_CATEGORIES: Android's native ApplicationInfo.category phone default categories.
 */
@Composable
fun SystemCategoryHomeCanvas(
    allApps: List<AppInfo>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onTapApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    pageMode: String = LauncherPreferences.PAGE_MODE_SMART_CATEGORIES,
    folders: List<FolderWithApps> = emptyList(),
    onOpenFolder: (String) -> Unit = {},
    onOpenLayoutPicker: () -> Unit = onLongPressEmptySpace,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    val normalizedMode = LauncherPreferences.normalizeHomePageLayoutMode(pageMode)
    val visibleApps = remember(allApps) {
        allApps.filterNot { it.isHidden }.sortedBy { it.displayLabel.lowercase() }
    }
    val gridCols = HomeGridPolicy.clampColumns(settings.gridColumns, layoutPolicy.isCompact)
    val cardCols = if (layoutPolicy.isCompact) 2 else 3

    var expandedGroupTitle by remember(normalizedMode) { mutableStateOf<String?>(null) }
    var selectedLetter by remember(normalizedMode) { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onLongPressEmptySpace() })
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle upper mode header with 1-tap switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .omniGlassSurface(shape = CircleShape)
                        .omniPressScale(0.96f, onClick = onOpenLayoutPicker)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = when (normalizedMode) {
                            LauncherPreferences.PAGE_MODE_ALL_APPS -> Icons.Rounded.Apps
                            LauncherPreferences.PAGE_MODE_FOLDERS -> Icons.Rounded.Folder
                            LauncherPreferences.PAGE_MODE_PHONE_CATEGORIES -> Icons.Rounded.PhoneAndroid
                            else -> Icons.Rounded.Category
                        },
                        contentDescription = null,
                        tint = tokens.colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = expandedGroupTitle ?: LauncherPreferences.homePageLayoutModeLabel(normalizedMode),
                        style = tokens.typography.labelLarge,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Change page layout",
                        tint = tokens.colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (expandedGroupTitle != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .omniGlassSurface(shape = CircleShape, strong = true)
                            .omniPressScale(0.96f) { expandedGroupTitle = null }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "All Groups",
                            style = tokens.typography.labelMedium,
                            color = tokens.colors.accent
                        )
                    }
                } else {
                    Text(
                        text = "${visibleApps.size} apps",
                        style = tokens.typography.labelMedium,
                        color = tokens.colors.directWallpaperText.copy(alpha = 0.80f)
                    )
                }
            }

            when (normalizedMode) {
                LauncherPreferences.PAGE_MODE_ALL_APPS -> {
                    // Quick A-Z filter row for effortless scrolling across all apps without folders
                    val availableLetters = remember(visibleApps) {
                        visibleApps
                            .mapNotNull { app ->
                                val ch = app.displayLabel.firstOrNull()?.uppercaseChar() ?: return@mapNotNull null
                                if (ch in 'A'..'Z') ch.toString() else "#"
                            }
                            .distinct()
                            .sorted()
                    }
                    if (availableLetters.size > 4) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                OmniFilterChip(
                                    label = "All",
                                    selected = selectedLetter == null,
                                    onClick = { selectedLetter = null }
                                )
                            }
                            items(availableLetters, key = { it }) { letter ->
                                OmniFilterChip(
                                    label = letter,
                                    selected = selectedLetter == letter,
                                    onClick = { selectedLetter = if (selectedLetter == letter) null else letter }
                                )
                            }
                        }
                    }

                    val filteredApps = remember(visibleApps, selectedLetter) {
                        val sel = selectedLetter ?: return@remember visibleApps
                        visibleApps.filter { app ->
                            val ch = app.displayLabel.firstOrNull()?.uppercaseChar()
                            if (sel == "#") ch == null || ch !in 'A'..'Z'
                            else ch?.toString() == sel
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridCols),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = filteredApps,
                            key = { it.appKey },
                            contentType = { "home_all_app" }
                        ) { app ->
                            AppIconTile(
                                app = app,
                                settings = settings,
                                iconCache = iconCache,
                                onTap = onTapApp,
                                onLongPress = onLongPressApp
                            )
                        }
                    }
                }

                LauncherPreferences.PAGE_MODE_FOLDERS -> {
                    val folderGroups: List<Triple<String, List<AppInfo>, String?>> = remember(folders, visibleApps) {
                        val appsByKey = visibleApps.associateBy { it.appKey }
                        val custom = folders
                            .map { fw -> Triple(fw.folder.title, fw.appKeys.mapNotNull { appsByKey[it] }, fw.folder.folderId) }
                            .filter { it.second.isNotEmpty() }
                        if (custom.isNotEmpty()) {
                            custom
                        } else {
                            // If user has no custom folders yet, present clean auto-grouped folders
                            visibleApps
                                .groupBy { it.category.displayName }
                                .entries
                                .sortedByDescending { it.value.size }
                                .map { (title, apps) -> Triple(title, apps, null) }
                        }
                    }

                    val activeGroup = expandedGroupTitle?.let { title ->
                        folderGroups.firstOrNull { it.first == title }
                    }

                    if (activeGroup != null) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridCols),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(activeGroup.second, key = { it.appKey }) { app ->
                                AppIconTile(
                                    app = app,
                                    settings = settings,
                                    iconCache = iconCache,
                                    onTap = onTapApp,
                                    onLongPress = onLongPressApp
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cardCols),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = folderGroups,
                                key = { (title, _, id) -> id ?: title }
                            ) { (title, apps, folderId) ->
                                CategoryOrFolderGlassCard(
                                    title = title,
                                    apps = apps,
                                    settings = settings,
                                    iconCache = iconCache,
                                    onTapCard = {
                                        if (folderId != null) onOpenFolder(folderId)
                                        else expandedGroupTitle = title
                                    },
                                    onTapApp = onTapApp,
                                    onLongPressApp = onLongPressApp
                                )
                            }
                        }
                    }
                }

                else -> {
                    // SMART_CATEGORIES or PHONE_CATEGORIES
                    val grouped: List<Pair<String, List<AppInfo>>> = remember(visibleApps, normalizedMode) {
                        val map = if (normalizedMode == LauncherPreferences.PAGE_MODE_PHONE_CATEGORIES) {
                            visibleApps.groupBy { it.phoneCategory }
                        } else {
                            visibleApps.groupBy { it.category.displayName }
                        }
                        map.entries
                            .filter { it.value.isNotEmpty() }
                            .sortedByDescending { it.value.size }
                            .map { it.key to it.value }
                    }

                    val activeApps = expandedGroupTitle?.let { title ->
                        grouped.firstOrNull { it.first == title }?.second
                    }

                    if (activeApps != null) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridCols),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = activeApps,
                                key = { it.appKey },
                                contentType = { "sys_cat_app" }
                            ) { app ->
                                AppIconTile(
                                    app = app,
                                    settings = settings,
                                    iconCache = iconCache,
                                    onTap = onTapApp,
                                    onLongPress = onLongPressApp
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cardCols),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = grouped,
                                key = { it.first },
                                contentType = { "sys_cat_card" }
                            ) { (title, apps) ->
                                CategoryOrFolderGlassCard(
                                    title = title,
                                    apps = apps,
                                    settings = settings,
                                    iconCache = iconCache,
                                    onTapCard = { expandedGroupTitle = title },
                                    onTapApp = onTapApp,
                                    onLongPressApp = onLongPressApp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryOrFolderGlassCard(
    title: String,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onTapCard: () -> Unit,
    onTapApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit
) {
    val tokens = LocalOmniTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .omniGlassSurface(shape = RoundedCornerShape(24.dp))
            .clickable(onClick = onTapCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = tokens.typography.labelLarge,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${apps.size}",
                style = tokens.typography.labelMedium,
                color = tokens.colors.textSecondary
            )
        }

        val preview = apps.take(4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (rowStart in 0 until preview.size step 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (idx in rowStart until minOf(rowStart + 2, preview.size)) {
                        val app = preview[idx]
                        AppIconTile(
                            app = app,
                            settings = settings,
                            iconCache = iconCache,
                            baseIconSize = 46.dp,
                            showLabel = false,
                            onTap = onTapApp,
                            onLongPress = onLongPressApp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (preview.size - rowStart == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
