package com.omnilauncher.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.LocalOmniLayoutPolicy
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.folders.CoverFolderTile
import com.omnilauncher.app.ui.folders.LargeFolderCard
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeGridCanvas(
    pageIndex: Int,
    pageCount: Int,
    gridItems: List<HomeItemEntity>,
    appsByKey: Map<String, AppInfo>,
    foldersById: Map<String, FolderWithApps>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onTapApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    onSwipeUpToDrawer: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onAddAppsToPage: () -> Unit,
    isEditMode: Boolean = false,
    onMoveItem: (String, Int) -> Unit = { _, _ -> },
    onReorderItem: (Int, Int) -> Unit = { _, _ -> },
    onMoveItemToPage: (String, Int) -> Unit = { _, _ -> },
    onRemoveItem: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    val haptic = LocalHapticFeedback.current
    val currentOpenDrawer by rememberUpdatedState(onSwipeUpToDrawer)
    val currentEditMode by rememberUpdatedState(isEditMode)
    val currentOnReorder by rememberUpdatedState(onReorderItem)

    // Local optimistic list keeps drag-and-drop responsive
    var localItems by remember(gridItems) { mutableStateOf(gridItems) }
    var selectedEditItemId by remember(isEditMode, pageIndex) { mutableStateOf<String?>(null) }
    var showOverflowSheet by remember { mutableStateOf(false) }

    val lazyGridState = rememberLazyGridState()
    val reorderableGridState = rememberReorderableLazyGridState(lazyGridState) { from, to ->
        val fromIdx = from.index
        val toIdx = to.index
        if (fromIdx in localItems.indices && toIdx in localItems.indices && fromIdx != toIdx) {
            localItems = localItems.toMutableList().apply {
                add(toIdx, removeAt(fromIdx))
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnReorder(fromIdx, toIdx)
        }
    }

    val drawerTriggerScrollConnection = remember {
        object : NestedScrollConnection {
            private var overscrollUpPx = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!currentEditMode && source == NestedScrollSource.UserInput) {
                    if (available.y < -4f) {
                        overscrollUpPx += -available.y
                        if (overscrollUpPx > 90f) {
                            overscrollUpPx = 0f
                            currentOpenDrawer()
                        }
                    } else if (available.y > 4f || consumed.y != 0f) {
                        overscrollUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!currentEditMode && available.y < -900f) {
                    overscrollUpPx = 0f
                    currentOpenDrawer()
                }
                overscrollUpPx = 0f
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(drawerTriggerScrollConnection)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onLongPressEmptySpace() })
            }
    ) {
        val effectiveGrid = remember(settings.gridColumns, settings.gridRows, layoutPolicy.isCompact, maxHeight) {
            HomeGridPolicy.effectiveGrid(
                settings = settings,
                isCompact = layoutPolicy.isCompact,
                availableHeightDp = (maxHeight.value - 16f).coerceAtLeast(HomeGridPolicy.MIN_TILE_DP)
            )
        }
        // Smoothly scrollable Home grid renders all items on this page
        val visibleItems = localItems
        val overflowItems = emptyList<HomeItemEntity>()

        if (localItems.isEmpty()) {
            if (isEditMode || settings.showHomeAddButton) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = layoutPolicy.horizontalMargin),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassSurface(shape = tokens.radii.sheet, strong = true)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.surfaceSelected),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddToHomeScreen,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "Home Page ${pageIndex + 1}",
                        style = tokens.typography.headlineSmall,
                        color = tokens.colors.textPrimary
                    )
                    Text(
                        text = "Swipe up for the App Drawer, swipe sideways to switch pages, or add apps here.",
                        style = tokens.typography.bodyMedium,
                        color = tokens.colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    OmniButton(
                        label = "Add Apps to Page ${pageIndex + 1}",
                        icon = Icons.Rounded.Add,
                        onClick = onAddAppsToPage
                    )
                }
            }
            } else {
                // Clean, clutter-free Home canvas when Add Apps button is hidden
                Spacer(modifier = Modifier.fillMaxSize())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Explicit overflow banner whenever gridRows/gridColumns leaves items off-page
                if (overflowItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = layoutPolicy.horizontalMargin, vertical = 4.dp)
                            .omniGlassSurface(shape = tokens.radii.control, strong = true, accentBorder = true)
                            .clickable(role = Role.Button) { showOverflowSheet = true }
                            .heightIn(min = tokens.dimens.minTouchTarget)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = tokens.colors.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${overflowItems.size} item${if (overflowItems.size == 1) "" else "s"} don't fit in ${effectiveGrid.cols}×${effectiveGrid.rows}",
                                style = tokens.typography.labelLarge,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Review",
                            style = tokens.typography.labelLarge,
                            color = tokens.colors.accent
                        )
                    }
                }

                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Fixed(effectiveGrid.cols),
                    userScrollEnabled = true,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(HomeGridPolicy.ROW_GAP_DP.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = visibleItems,
                        key = { _, item -> item.itemId },
                        contentType = { _, item -> item.itemType },
                        span = { _, item ->
                            val folder = if (item.itemType == HomeItemEntity.TYPE_FOLDER) foldersById[item.refId] else null
                            val span = if (folder?.folder?.displayMode == FolderEntity.DISPLAY_MODE_LARGE_EXPANDABLE) {
                                2.coerceAtMost(effectiveGrid.cols)
                            } else {
                                item.spanX.coerceIn(1, effectiveGrid.cols)
                            }
                            GridItemSpan(span)
                        }
                    ) { _, item ->
                        ReorderableItem(reorderableGridState, key = item.itemId) { isDragging ->
                            val isSelectedForEdit = isEditMode && selectedEditItemId == item.itemId
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging && !tokens.motion.reducedMotion) 1.06f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "gridDragScale"
                            )
                            val dragModifier = if (isEditMode) {
                                Modifier.draggableHandle(
                                    onDragStarted = {
                                        selectedEditItemId = item.itemId
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                )
                            } else {
                                Modifier
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = HomeGridPolicy.MIN_TILE_DP.dp, max = effectiveGrid.cellHeightDp.dp)
                                    .zIndex(if (isDragging) 12f else 0f)
                                    .graphicsLayer {
                                        scaleX = dragScale
                                        scaleY = dragScale
                                        alpha = if (isDragging) 0.94f else 1f
                                    }
                                    .then(
                                        if (isSelectedForEdit) {
                                            Modifier
                                                .clip(tokens.radii.control)
                                                .background(tokens.colors.surfaceSelected)
                                                .border(1.5.dp, tokens.colors.accent, tokens.radii.control)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(dragModifier),
                                contentAlignment = Alignment.Center
                            ) {
                                when (item.itemType) {
                                    HomeItemEntity.TYPE_APP -> {
                                        appsByKey[item.refId]?.let { app ->
                                            AppIconTile(
                                                app = app,
                                                settings = settings,
                                                iconCache = iconCache,
                                                onTap = {
                                                    if (isEditMode) {
                                                        selectedEditItemId = if (selectedEditItemId == item.itemId) null else item.itemId
                                                    } else {
                                                        onTapApp(it)
                                                    }
                                                },
                                                onLongPress = {
                                                    if (isEditMode) selectedEditItemId = item.itemId else onLongPressApp(it)
                                                },
                                                onSwipeUp = onSwipeUpApp
                                            )
                                        }
                                    }
                                    HomeItemEntity.TYPE_FOLDER -> {
                                        foldersById[item.refId]?.let { folderWithApps ->
                                            val folderApps = folderWithApps.appKeys.mapNotNull { appsByKey[it] }
                                            when (folderWithApps.folder.displayMode) {
                                                FolderEntity.DISPLAY_MODE_LARGE_EXPANDABLE -> LargeFolderCard(
                                                    folder = folderWithApps.folder,
                                                    apps = folderApps,
                                                    iconCache = iconCache,
                                                    onLaunchApp = { if (isEditMode) selectedEditItemId = item.itemId else onTapApp(it) },
                                                    onOpenFolder = { if (isEditMode) selectedEditItemId = item.itemId else onOpenFolder(folderWithApps.folder.folderId) }
                                                )
                                                FolderEntity.DISPLAY_MODE_COVER -> CoverFolderTile(
                                                    folder = folderWithApps.folder,
                                                    apps = folderApps,
                                                    iconCache = iconCache,
                                                    onLaunchFirstApp = {
                                                        if (isEditMode) selectedEditItemId = item.itemId
                                                        else folderApps.firstOrNull()?.let(onTapApp) ?: onOpenFolder(folderWithApps.folder.folderId)
                                                    },
                                                    onOpenFolder = { if (isEditMode) selectedEditItemId = item.itemId else onOpenFolder(folderWithApps.folder.folderId) }
                                                )
                                                else -> CoverFolderTile(
                                                    folder = folderWithApps.folder,
                                                    apps = folderApps,
                                                    iconCache = iconCache,
                                                    onLaunchFirstApp = { if (isEditMode) selectedEditItemId = item.itemId else onOpenFolder(folderWithApps.folder.folderId) },
                                                    onOpenFolder = { if (isEditMode) selectedEditItemId = item.itemId else onOpenFolder(folderWithApps.folder.folderId) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 48dp accessible Edit Mode action bar for the selected tile (replaces 21dp micro buttons)
                AnimatedVisibility(
                    visible = isEditMode && selectedEditItemId != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val selId = selectedEditItemId ?: return@AnimatedVisibility
                    val selIndex = localItems.indexOfFirst { it.itemId == selId }
                    if (selIndex >= 0) {
                        val selItem = localItems[selIndex]
                        val selLabel = when (selItem.itemType) {
                            HomeItemEntity.TYPE_APP -> appsByKey[selItem.refId]?.displayLabel ?: "App"
                            HomeItemEntity.TYPE_FOLDER -> foldersById[selItem.refId]?.folder?.title ?: "Folder"
                            else -> "Item"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = layoutPolicy.horizontalMargin, vertical = 4.dp)
                                .omniGlassSurface(shape = tokens.radii.card, strong = true, accentBorder = true)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selLabel,
                                style = tokens.typography.labelLarge,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (pageIndex > 0) {
                                    OmniIconButton(
                                        icon = Icons.Rounded.FirstPage,
                                        contentDescription = "Move $selLabel to previous page",
                                        tint = tokens.colors.accent,
                                        onClick = {
                                            onMoveItemToPage(selId, pageIndex - 1)
                                            selectedEditItemId = null
                                        }
                                    )
                                }
                                OmniIconButton(
                                    icon = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Move $selLabel earlier",
                                    enabled = selIndex > 0,
                                    onClick = { onMoveItem(selId, -1) }
                                )
                                OmniIconButton(
                                    icon = Icons.Rounded.ChevronRight,
                                    contentDescription = "Move $selLabel later",
                                    enabled = selIndex < localItems.lastIndex,
                                    onClick = { onMoveItem(selId, 1) }
                                )
                                if (pageIndex + 1 < pageCount || pageCount < HomeGridPolicy.MAX_PAGES) {
                                    OmniIconButton(
                                        icon = Icons.Rounded.LastPage,
                                        contentDescription = "Move $selLabel to next page",
                                        tint = tokens.colors.accent,
                                        onClick = {
                                            onMoveItemToPage(selId, pageIndex + 1)
                                            selectedEditItemId = null
                                        }
                                    )
                                }
                                OmniIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove $selLabel from Home",
                                    tint = tokens.colors.error,
                                    onClick = {
                                        onRemoveItem(selId)
                                        selectedEditItemId = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showOverflowSheet && overflowItems.isNotEmpty()) {
            ModalBottomSheet(
                onDismissRequest = { showOverflowSheet = false },
                containerColor = tokens.colors.surfaceSolid,
                contentColor = tokens.colors.textPrimary,
                shape = tokens.radii.bottomSheetTop
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Overflow Items (${overflowItems.size})",
                        style = tokens.typography.headlineSmall,
                        color = tokens.colors.textPrimary
                    )
                    Text(
                        text = "These items exceed the current ${effectiveGrid.cols}×${effectiveGrid.rows} grid on Page ${pageIndex + 1}. Move them to another page or remove them from Home.",
                        style = tokens.typography.bodyMedium,
                        color = tokens.colors.textSecondary
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        items(overflowItems, key = { it.itemId }) { item ->
                            val title = when (item.itemType) {
                                HomeItemEntity.TYPE_APP -> appsByKey[item.refId]?.displayLabel ?: item.refId
                                HomeItemEntity.TYPE_FOLDER -> foldersById[item.refId]?.folder?.title ?: "Folder"
                                else -> "Home Item"
                            }
                            Surface(
                                shape = tokens.radii.control,
                                color = tokens.colors.surfaceRaised,
                                border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = tokens.dimens.minRowHeight)
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        style = tokens.typography.bodyLarge,
                                        color = tokens.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (pageIndex + 1 < HomeGridPolicy.MAX_PAGES) {
                                        OmniButton(
                                            label = "Next page",
                                            style = OmniButtonStyle.TONAL,
                                            onClick = { onMoveItemToPage(item.itemId, pageIndex + 1) }
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    OmniIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove $title from Home",
                                        tint = tokens.colors.error,
                                        onClick = { onRemoveItem(item.itemId) }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
