package com.omnilauncher.app.ui.home

import android.content.pm.ShortcutInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.ui.customizer.AppCustomizerSheet
import com.omnilauncher.app.ui.customizer.AppQuickActionMenu
import com.omnilauncher.app.ui.customizer.ThemeStudioBottomSheet
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.components.OmniPageIndicator
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.folders.FolderIconPackPickerSheet
import com.omnilauncher.app.ui.folders.FolderIconPreset
import com.omnilauncher.app.ui.folders.FolderIconStyle
import com.omnilauncher.app.ui.folders.FolderOverlay
import com.omnilauncher.app.ui.folders.MultiAppPickerDialog
import com.omnilauncher.app.ui.themestore.QuickThemeStripSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    pageIndex: Int,
    homePageCount: Int,
    showFocusChip: Boolean = true,
    onSelectHomePage: (Int) -> Unit,
    onOpenFocusHub: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit = onOpenDrawer,
    onOpenThemeHub: () -> Unit,
    onOpenCustomCreator: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeepCustomization: () -> Unit,
    onOpenIconStudio: () -> Unit = {},
    onOpenQuickControls: () -> Unit = {},
    onAddWidget: () -> Unit,
    showBottomChrome: Boolean = true,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalOmniTokens.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pageGridItems = remember(state.gridItemsByPage, pageIndex) {
        state.gridItemsByPage[pageIndex].orEmpty()
    }
    var showHomeMenuSheet by remember { mutableStateOf(false) }
    var showWidgetPickerSheet by remember { mutableStateOf(false) }
    val pageLayoutMode = state.settings.layoutModeForPage(pageIndex)
    val isSystemCategoriesHome = pageLayoutMode != LauncherPreferences.PAGE_MODE_CLASSIC

    val dockApps = remember(state.dockItems, state.appsByKey) {
        state.dockItems.mapNotNull { state.appsByKey[it.refId] }
    }

    LaunchedEffect(Unit) {
        viewModel.biometricUnlockRequests.collect { lockedApp ->
            val activity = context as? FragmentActivity
            if (activity != null) {
                viewModel.biometricAuthManager.authenticate(
                    activity = activity,
                    title = "Unlock ${lockedApp.displayLabel}",
                    subtitle = "Authenticate to open this locked app",
                    onSuccess = { viewModel.launchApp(lockedApp, bypassLock = true) },
                    onError = {}
                )
            }
        }
    }

    LaunchedEffect(state.lastRemovedItem?.itemId) {
        val removed = state.lastRemovedItem ?: return@LaunchedEffect
        val label = state.appsByKey[removed.refId]?.displayLabel
            ?: state.foldersById[removed.refId]?.folder?.title
            ?: "Item"
        val res = snackbarHostState.showSnackbar(
            message = "Removed $label from Home",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
        if (res == SnackbarResult.ActionPerformed) {
            viewModel.undoRemoveFromHome()
        } else {
            viewModel.clearLastRemovedItem()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Reference Edit Mode Top Bar: "Home · Page X of Y" + frosted "Done" pill
            AnimatedVisibility(
                visible = state.isEditMode,
                enter = fadeIn(tween(180)) + expandVertically(OmniMotion.fluidSpring()),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Home · Page ${pageIndex + 1} of $homePageCount",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (homePageCount < HomeGridPolicy.MAX_PAGES) {
                            Box(
                                modifier = Modifier
                                    .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.85.dp)
                                    .omniPressScale(0.95f) {
                                        val newIdx = viewModel.addNewHomePage()
                                        onSelectHomePage(newIdx)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text("+ Page", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                                .omniPressScale(0.95f) { viewModel.toggleEditMode() }
                                .padding(horizontal = 18.dp, vertical = 7.dp)
                        ) {
                            Text("Done", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (!state.isEditMode) {
                Spacer(Modifier.height(10.dp))
            }

            // Clean Glanceable Clock & Weather on Page 1 only
            if (pageIndex == 0) {
                GlanceableHeader(
                    batteryPercent = state.batteryPercent,
                    nowPlaying = state.nowPlaying,
                    nextEvent = state.nextEvent,
                    onMediaKey = { code -> viewModel.dispatchMediaKey(code) },
                    clockStyleOverride = state.settings.clockStyleOverride,
                    focusDefaultMinutes = state.settings.focusDefaultMinutes,
                    focusModeEnabled = state.settings.focusModeEnabled,
                    showHelpDots = false,
                    onOpenSearch = onOpenSearch,
                    onOpenFocus = if (showFocusChip) onOpenFocusHub else null,
                    onOpenThemes = onOpenThemeHub,
                    onOpenControls = onOpenQuickControls,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            if (isSystemCategoriesHome) {
                SystemCategoryHomeCanvas(
                    allApps = state.apps,
                    settings = state.settings,
                    iconCache = viewModel.iconCache,
                    onTapApp = { viewModel.launchApp(it) },
                    onLongPressApp = { viewModel.openQuickAction(it) },
                    onLongPressEmptySpace = { showHomeMenuSheet = true },
                    pageMode = pageLayoutMode,
                    folders = state.foldersById.values.toList(),
                    onOpenFolder = { viewModel.openFolder(it) },
                    onOpenLayoutPicker = { showHomeMenuSheet = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                HomeGridCanvas(
                    pageIndex = pageIndex,
                    pageCount = homePageCount,
                    gridItems = pageGridItems,
                    appsByKey = state.appsByKey,
                    foldersById = state.foldersById,
                    settings = state.settings,
                    iconCache = viewModel.iconCache,
                    onTapApp = { viewModel.launchApp(it) },
                    onLongPressApp = { viewModel.openQuickAction(it) },
                    onSwipeUpApp = { viewModel.handleSwipeUp(it, onOpenDrawer = onOpenDrawer) },
                    onSwipeUpToDrawer = onOpenDrawer,
                    onOpenFolder = { viewModel.openFolder(it) },
                    onLongPressEmptySpace = { showHomeMenuSheet = true },
                    onAddAppsToPage = { viewModel.openAddAppsDialog(pageIndex) },
                    isEditMode = state.isEditMode,
                    onMoveItem = { itemId, delta -> viewModel.moveGridItem(itemId, pageIndex, delta) },
                    onReorderItem = { fromIdx, toIdx -> viewModel.reorderGridItems(pageIndex, fromIdx, toIdx) },
                    onMoveItemToPage = { itemId, targetPage ->
                        viewModel.moveGridItemToPage(itemId, targetPage)
                        onSelectHomePage(targetPage)
                    },
                    onRemoveItem = { itemId -> viewModel.removeFromHome(itemId) },
                    extraBottomPaddingDp = if (showBottomChrome) 0f else 196f,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            // Reference Edit Mode Bottom 5-Tool Frosted Dock: Wallpaper | Widgets | Grid | Dock | Theme
            AnimatedVisibility(
                visible = state.isEditMode,
                enter = fadeIn(tween(180)) + expandVertically(OmniMotion.fluidSpring()),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .omniGlassSurface(shape = RoundedCornerShape(24.dp), strong = true, borderWidth = 0.9.dp)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val editTools = listOf(
                        Triple(Icons.Rounded.Image, "Wallpaper", onOpenThemeHub),
                        Triple(Icons.Rounded.Widgets, "Widgets", { showWidgetPickerSheet = true }),
                        Triple(Icons.Rounded.GridView, "Grid", onOpenDeepCustomization),
                        Triple(Icons.Rounded.Dock, "Dock", { viewModel.toggleDockEditMode() }),
                        Triple(Icons.Rounded.Palette, "Theme", onOpenThemeHub)
                    )
                    editTools.forEach { (icon, label, action) ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = action)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(21.dp))
                            Text(label, color = Color.White.copy(alpha = 0.90f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (showBottomChrome && !state.isEditMode) {
                // Accessible Multi-Page Indicator Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OmniPageIndicator(
                        pageCount = homePageCount,
                        currentPage = pageIndex,
                        showFocusChip = showFocusChip,
                        isEditMode = state.isEditMode,
                        canAddPage = homePageCount < HomeGridPolicy.MAX_PAGES,
                        onSelectPage = onSelectHomePage,
                        onOpenFocusHub = onOpenFocusHub,
                        onAddPage = {
                            val newIdx = viewModel.addNewHomePage()
                            onSelectHomePage(newIdx)
                        }
                    )
                }

                AdaptiveDock(
                    dockApps = dockApps,
                    settings = state.settings,
                    iconCache = viewModel.iconCache,
                    batteryPercent = state.batteryPercent,
                    onOpenDrawer = onOpenDrawer,
                    onOpenSearch = onOpenSearch,
                    onOpenQuickControls = onOpenQuickControls,
                    onTapApp = { viewModel.launchApp(it) },
                    onLongPressApp = { viewModel.openQuickAction(it) },
                    onSwipeUpApp = { viewModel.handleSwipeUp(it, onOpenDrawer = onOpenDrawer) },
                    isEditMode = state.isDockEditMode || state.isEditMode,
                    onToggleDockEdit = { viewModel.toggleDockEditMode() },
                    onAddDockApp = { viewModel.openDockAppPicker(null) },
                    onReplaceDockApp = { viewModel.openDockAppPicker(it.appKey) },
                    onRemoveDockApp = { viewModel.removeDockApp(it.appKey) },
                    onMoveDockApp = { app, delta -> viewModel.moveDockApp(app.appKey, delta) }
                )
            } else if (isSystemCategoriesHome) {
                Spacer(Modifier.height(192.dp))
            }
        }

        if (showWidgetPickerSheet) {
            HomeWidgetPickerBottomSheet(
                onDismiss = { showWidgetPickerSheet = false },
                onPickSystemWidget = {
                    showWidgetPickerSheet = false
                    onAddWidget()
                }
            )
        }

        if (showHomeMenuSheet) {
            HomeLongPressMenuSheet(
                pageIndex = pageIndex,
                homePageCount = homePageCount,
                settings = state.settings,
                isEditMode = state.isEditMode,
                onDismiss = { showHomeMenuSheet = false },
                onSetHomePageCount = { viewModel.setHomePageCount(it) },
                onSelectHomePage = onSelectHomePage,
                onSetHomeLayoutMode = { viewModel.setHomeLayoutMode(it) },
                onSetPageLayoutMode = { viewModel.setPageLayoutMode(pageIndex, it) },
                onSetShowHomeAddButton = { viewModel.setShowHomeAddButton(it) },
                onSelectAccentColor = { hex ->
                    viewModel.updateSettings(state.settings.copy(accentColorHex = hex, dynamicMaterialYou = false))
                },
                onToggleEditMode = { viewModel.toggleEditMode() },
                onManagePageApps = { viewModel.openAddAppsDialog(pageIndex) },
                onAddWidget = onAddWidget,
                onOpenThemeHub = onOpenThemeHub,
                onOpenIconStudio = onOpenIconStudio,
                onOpenQuickControls = onOpenQuickControls,
                onOpenSettings = onOpenSettings
            )
        }

        QuickThemeStripSheet(
            visible = state.isQuickThemeStripOpen,
            activeTheme = state.activeTheme,
            themes = state.allThemes,
            onApplyTheme = { viewModel.applyTheme(it) },
            onCycleNext = { viewModel.cycleNextTheme() },
            onOpenThemeHub = {
                viewModel.setQuickThemeStripOpen(false)
                onOpenThemeHub()
            },
            onOpenCustomCreator = {
                viewModel.setQuickThemeStripOpen(false)
                onOpenCustomCreator()
            },
            onDismiss = { viewModel.setQuickThemeStripOpen(false) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 50.dp, start = 14.dp, end = 14.dp)
        )

        state.openFolderId?.let { folderId ->
            state.foldersById[folderId]?.let { folderWithApps ->
                FolderOverlay(
                    folderWithApps = folderWithApps,
                    allApps = state.apps,
                    appsByKey = state.appsByKey,
                    settings = state.settings,
                    iconCache = viewModel.iconCache,
                    onDismiss = { viewModel.closeFolder() },
                    onLaunchApp = { viewModel.launchApp(it) },
                    onLongPressApp = { viewModel.openQuickAction(it) },
                    onRenameFolder = { viewModel.renameFolder(folderId, it) },
                    onUpdateFolderApps = { viewModel.updateFolderApps(folderId, it) },
                    onChangeDisplayMode = { viewModel.changeFolderMode(folderId, it) },
                    onDeleteFolder = { viewModel.deleteFolder(folderId) },
                    onOpenIconPackPicker = { viewModel.openFolderIconPicker(folderId) }
                )
            }
        }

        state.iconPackFolderId?.let { folderId ->
            state.foldersById[folderId]?.let { folderWithApps ->
                FolderIconPackPickerSheet(
                    folderName = folderWithApps.folder.title,
                    initialPreset = FolderIconPreset.fromName(folderWithApps.folder.coverIconPreset),
                    initialTintHex = folderWithApps.folder.coverTintHex,
                    initialStyle = FolderIconStyle.fromName(folderWithApps.folder.coverIconStyle),
                    initialCustomImageUri = folderWithApps.folder.coverIconPath,
                    showHelpDots = state.settings.showHelpDots,
                    onDismiss = { viewModel.closeFolderIconPicker() },
                    onApply = { selection -> viewModel.updateFolderIcon(folderId, selection) }
                )
            }
        }

        state.quickActionApp?.let { app ->
            val shortcuts by produceState<List<ShortcutInfo>>(emptyList(), app.appKey) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        viewModel.launcherAppsManager.getShortcuts(app.packageName, app.userHandle)
                    }.getOrDefault(emptyList())
                }
            }
            AppQuickActionMenu(
                app = app,
                iconCache = viewModel.iconCache,
                shortcuts = shortcuts,
                onDismiss = { viewModel.dismissQuickAction() },
                onEdit = { viewModel.openAppCustomizer(it) },
                onAddToFolder = { viewModel.openAddToFolderPicker(it) },
                onToggleLock = { viewModel.toggleLockApp(it) },
                onToggleHide = { viewModel.toggleHideApp(it) },
                onAppInfo = { viewModel.appRepository.openAppInfo(it.packageName) },
                onUninstall = { viewModel.appRepository.uninstallApp(it.packageName) },
                onLaunchShortcut = { viewModel.launcherAppsManager.launchShortcut(it) }
            )
        }

        state.addToFolderApp?.let { targetApp ->
            AddToFolderGlassSheet(
                app = targetApp,
                folders = state.folders,
                onSelectExistingFolder = { folderId -> viewModel.addAppToFolder(targetApp, folderId) },
                onCreateNewFolder = { title -> viewModel.createNewFolderWithApp(targetApp, title, pageIndex) },
                onDismiss = { viewModel.dismissAddToFolderPicker() }
            )
        }

        state.addAppsDialogPage?.let { targetPage ->
            val currentKeys = remember(state.gridItemsByPage, targetPage) {
                state.gridItemsByPage[targetPage].orEmpty()
                    .filter { it.itemType == HomeItemEntity.TYPE_APP }
                    .map { it.refId }
            }
            MultiAppPickerDialog(
                allApps = state.apps,
                initialSelectedKeys = currentKeys,
                onConfirm = { chosen -> viewModel.syncAppsForHomePage(chosen, targetPage) },
                onDismiss = { viewModel.dismissAddAppsDialog() },
                iconCache = viewModel.iconCache
            )
        }

        state.editingApp?.let { app ->
            AppCustomizerSheet(
                app = app,
                installedApps = state.apps,
                appRepository = viewModel.appRepository,
                iconPackParser = viewModel.iconPackParser,
                iconCache = viewModel.iconCache,
                showHelpDots = state.settings.showHelpDots,
                onDismiss = { viewModel.closeAppCustomizer() }
            )
        }

        if (state.isThemeStudioOpen) {
            ThemeStudioBottomSheet(
                settings = state.settings,
                onUpdateSettings = { viewModel.updateSettings(it) },
                onOpenThemeHub = {
                    viewModel.setThemeStudioOpen(false)
                    onOpenThemeHub()
                },
                onOpenSettings = {
                    viewModel.setThemeStudioOpen(false)
                    onOpenSettings()
                },
                onDismiss = { viewModel.setThemeStudioOpen(false) }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 128.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToFolderGlassSheet(
    app: AppInfo,
    folders: List<FolderWithApps>,
    onSelectExistingFolder: (String) -> Unit,
    onCreateNewFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newFolderTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = tokens.colors.scrim,
        dragHandle = null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(24.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.textTertiary.copy(alpha = 0.45f))
                )

                Text(
                    text = "Add ${app.displayLabel} to Folder",
                    style = tokens.typography.titleMedium,
                    color = tokens.colors.textPrimary
                )

                OmniHeadingText("Create New Folder")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        BasicTextField(
                            value = newFolderTitle,
                            onValueChange = { newFolderTitle = it },
                            singleLine = true,
                            textStyle = TextStyle(color = tokens.colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(tokens.colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (newFolderTitle.isEmpty()) {
                                    Text("Folder name (e.g. Work)", color = tokens.colors.textSecondary, fontSize = 14.sp)
                                }
                                inner()
                            }
                        )
                    }
                    OmniButton(
                        label = "Create",
                        style = OmniButtonStyle.PRIMARY,
                        onClick = {
                            onCreateNewFolder(newFolderTitle.ifBlank { "${app.displayLabel} Folder" })
                        }
                    )
                }

                if (folders.isNotEmpty()) {
                    OmniHeadingText("Existing Folders")
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(folders, key = { it.folder.folderId }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.colors.surfaceRaised)
                                    .border(1.dp, tokens.colors.outlineSubtle, RoundedCornerShape(16.dp))
                                    .clickable { onSelectExistingFolder(item.folder.folderId) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(18.dp))
                                    Text(item.folder.title, style = tokens.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = tokens.colors.textPrimary)
                                }
                                Text("${item.appKeys.size} apps", style = tokens.typography.labelMedium, color = tokens.colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeWidgetPickerBottomSheet(
    onDismiss: () -> Unit,
    onPickSystemWidget: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xE6263438),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.36f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Widgets",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            val cards = listOf(
                Triple("Clock", "09:42 · Minimal Dial", Icons.Rounded.Schedule),
                Triple("Calendar", "Next Event · Agenda", Icons.Rounded.CalendarToday),
                Triple("Battery", "Device Power & Rings", Icons.Rounded.BatteryChargingFull),
                Triple("Media", "Now Playing & Controls", Icons.Rounded.GraphicEq)
            )
            cards.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { (title, subtitle, icon) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .omniPressScale(0.96f, onClick = onPickSystemWidget),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .omniGlassSurface(shape = RoundedCornerShape(18.dp), strong = false, borderWidth = 0.9.dp)
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color(0xFFEAE5DC), modifier = Modifier.size(26.dp))
                                    Text(subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 1)
                                }
                            }
                            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
