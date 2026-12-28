package com.omnilauncher.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniEditJiggle
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.folders.CoverFolderTile
import com.omnilauncher.app.ui.folders.LargeFolderCard
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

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
    extraBottomPaddingDp: Float = 0f,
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
    var rawPullUpPx by remember { mutableFloatStateOf(0f) }
    val animatedPullUpPx by animateFloatAsState(
        targetValue = if (tokens.motion.reducedMotion) 0f else rawPullUpPx.coerceIn(0f, 36f),
        animationSpec = OmniMotion.snappySpring(),
        label = "gridPullUpLift"
    )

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
                        rawPullUpPx = (overscrollUpPx * 0.35f).coerceIn(0f, 36f)
                        if (overscrollUpPx > 70f) {
                            overscrollUpPx = 0f
                            rawPullUpPx = 0f
                            currentOpenDrawer()
                        }
                    } else if (available.y > 4f || consumed.y != 0f) {
                        overscrollUpPx = 0f
                        rawPullUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!currentEditMode && available.y < -650f) {
                    overscrollUpPx = 0f
                    rawPullUpPx = 0f
                    currentOpenDrawer()
                }
                overscrollUpPx = 0f
                rawPullUpPx = 0f
                return Velocity.Zero
            }
        }
    }

    val canScrollTop by remember { derivedStateOf { lazyGridState.canScrollBackward } }
    val canScrollBottom by remember { derivedStateOf { lazyGridState.canScrollForward } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(drawerTriggerScrollConnection)
            .graphicsLayer {
                translationY = -animatedPullUpPx
            }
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

        if (localItems.isEmpty()) {
            if (isEditMode || settings.showHomeAddButton) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = layoutPolicy.horizontalMargin,
                            end = layoutPolicy.horizontalMargin,
                            bottom = extraBottomPaddingDp.dp
                        ),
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
                Spacer(modifier = Modifier.fillMaxSize())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Fixed(effectiveGrid.cols),
                    userScrollEnabled = true,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 6.dp,
                        bottom = (20f + extraBottomPaddingDp).dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(HomeGridPolicy.ROW_GAP_DP.dp, Alignment.Bottom),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            if (canScrollTop || canScrollBottom) {
                                val topStop = if (canScrollTop) 0.06f else 0f
                                val bottomStop = if (canScrollBottom) 0.90f else 1f
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to if (canScrollTop) Color.Transparent else Color.Black,
                                        topStop to Color.Black,
                                        bottomStop to Color.Black,
                                        1f to if (canScrollBottom) Color.Transparent else Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                ) {
                    itemsIndexed(
                        items = localItems,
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
                    ) { idx, item ->
                        ReorderableItem(reorderableGridState, key = item.itemId) { isDragging ->
                            val isSelectedForEdit = isEditMode && selectedEditItemId == item.itemId
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging && !tokens.motion.reducedMotion) 1.08f else 1f,
                                animationSpec = OmniMotion.bouncyTapSpring(),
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
                                    .animateItem()
                                    .fillMaxWidth()
                                    .heightIn(min = HomeGridPolicy.MIN_TILE_DP.dp, max = effectiveGrid.cellHeightDp.dp)
                                    .zIndex(if (isDragging) 12f else 0f)
                                    .omniEditJiggle(enabled = isEditMode && !isDragging, seed = idx)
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

                // 48dp accessible Edit Mode action bar with smooth spring slide/fade
                AnimatedVisibility(
                    visible = isEditMode && selectedEditItemId != null,
                    enter = fadeIn(tween(180)) + slideInVertically(OmniMotion.fluidSpring()) { it / 2 } + expandVertically(),
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 2 } + shrinkVertically()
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
    }
}
