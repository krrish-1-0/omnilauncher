package com.omnilauncher.app.ui.drawer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnilauncher.app.core.ai.AiAppPrediction
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.search.SearchResult
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.home.AppIconTile
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SmartAppDrawer(
    onClose: () -> Unit,
    focusSearchOnOpen: Boolean = false,
    onOpenHiddenSpace: () -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenSettings: () -> Unit,
    aiPredictions: List<AiAppPrediction> = emptyList(),
    onAutoFoldersClick: () -> Unit = {},
    onAddAppToHome: (AppInfo) -> Unit = {},
    onTogglePinToDock: (AppInfo) -> Unit = {},
    showHelpDots: Boolean = true,
    viewModel: DrawerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalOmniTokens.current
    val theme = LocalOmniTheme.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val swipeDownClosePx = remember(density) { with(density) { 64.dp.toPx() } }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    var longPressedApp by remember { mutableStateOf<AppInfo?>(null) }
    val handleClose: () -> Unit = {
        keyboardController?.hide()
        viewModel.clearSearch()
        onClose()
    }
    val currentOnClose by rememberUpdatedState(handleClose)

    DisposableEffect(Unit) {
        onDispose { viewModel.clearSearch() }
    }

    val dismissScrollConnection = remember {
        object : NestedScrollConnection {
            private var pullDownPx = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 4f) {
                        pullDownPx += available.y
                        if (pullDownPx > 120f) {
                            pullDownPx = 0f
                            currentOnClose()
                        }
                    } else if (available.y < -4f || consumed.y != 0f) {
                        pullDownPx = 0f
                    }
                }
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y > 1200f) currentOnClose()
                pullDownPx = 0f
                return Velocity.Zero
            }
        }
    }

    val displayedApps = remember(state.searchQuery, state.searchResults, state.allApps) {
        if (state.searchQuery.isBlank()) state.allApps
        else state.searchResults.filterIsInstance<SearchResult.App>().map { it.app }
    }

    val allowSwipeDownClose = state.searchQuery.isBlank() &&
        (state.drawerMode == DrawerMode.CATEGORIZED || state.drawerMode == DrawerMode.HORIZONTAL_PAGED)
    val currentAllowSwipeDownClose by rememberUpdatedState(allowSwipeDownClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(dismissScrollConnection)
            .pointerInput(swipeDownClosePx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val startPos = down.position
                    var maxPointers = 1
                    var totalDx = 0f
                    var totalDy = 0f

                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val pressed = event.changes.count { it.pressed }
                        if (pressed > maxPointers) maxPointers = pressed
                        if (pressed == 1) {
                            val change = event.changes.first()
                            totalDx = change.position.x - startPos.x
                            totalDy = change.position.y - startPos.y
                        }
                    } while (event.changes.any { it.pressed })

                    if (currentAllowSwipeDownClose && maxPointers == 1 && totalDy > swipeDownClosePx && abs(totalDy) > abs(totalDx) * 1.4f) {
                        currentOnClose()
                    }
                }
            }
            .background(
                Brush.verticalGradient(
                    if (tokens.colors.isDark) {
                        listOf(
                            Color(0xFF141E22).copy(alpha = 0.48f),
                            Color(0xFF141E22).copy(alpha = 0.58f),
                            Color(0xFF10181C).copy(alpha = 0.78f)
                        )
                    } else {
                        listOf(
                            tokens.colors.canvas.copy(alpha = 0.74f),
                            tokens.colors.canvas.copy(alpha = 0.84f),
                            tokens.colors.canvasElevated.copy(alpha = 0.92f)
                        )
                    }
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(tokens.colors.accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(540f, 0f),
                        radius = 780f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Pull handle (theme-aware contrast for both Dark & Light modes)
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.textTertiary.copy(alpha = 0.45f))
                        .clickable(onClick = handleClose)
                )
            }

            // 03 — NO-SCROLL DRAWER Header: "Apps · 133" + Lock, Color/Themes, View Mode & Settings
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(onClick = handleClose)
                ) {
                    Text(
                        text = "Apps",
                        style = tokens.typography.headlineSmall.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = tokens.colors.textPrimary
                    )
                    Text(
                        text = "· ${displayedApps.size}",
                        style = tokens.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                        color = tokens.colors.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val nextMode = remember(state.drawerMode) {
                        val idx = DrawerMode.ALL.indexOf(state.drawerMode)
                        DrawerMode.ALL[(idx + 1).coerceAtLeast(0) % DrawerMode.ALL.size]
                    }
                    IconButton(onClick = { viewModel.setDrawerMode(nextMode) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = when (state.drawerMode) {
                                DrawerMode.CATEGORIZED -> Icons.Rounded.Dashboard
                                DrawerMode.VERTICAL_GRID -> Icons.Rounded.GridView
                                DrawerMode.HORIZONTAL_PAGED -> Icons.Rounded.ViewCarousel
                                else -> Icons.Rounded.ViewAgenda
                            },
                            contentDescription = "Switch drawer view",
                            tint = tokens.colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onOpenHiddenSpace, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Hidden Space",
                            tint = tokens.colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onOpenThemeHub, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Themes & Colors",
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = tokens.colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Subtle mode selector strip only when user switches out of No-Scroll Categories
            if (state.drawerMode != DrawerMode.CATEGORIZED && state.searchQuery.isBlank()) {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DrawerMode.ALL, key = { it }) { mode ->
                            val label = when (mode) {
                                DrawerMode.VERTICAL_GRID -> "All"
                                DrawerMode.CATEGORIZED -> "Categories"
                                DrawerMode.MINIMAL_LIST -> "List"
                                DrawerMode.HORIZONTAL_PAGED -> "Paged"
                                else -> DrawerMode.label(mode)
                            }
                            OmniFilterChip(
                                label = label,
                                selected = state.drawerMode == mode,
                                onClick = { viewModel.setDrawerMode(mode) }
                            )
                        }
                    }
                }
            }

            val activeRenderMode = if (state.searchQuery.isNotBlank()) "SEARCH" else state.drawerMode
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activeRenderMode,
                    transitionSpec = {
                        fadeIn(tween(if (tokens.motion.reducedMotion) 80 else 200)) togetherWith
                            fadeOut(tween(if (tokens.motion.reducedMotion) 80 else 140))
                    },
                    label = "drawerModeTransition"
                ) { modeKey ->
                    when {
                        modeKey == "SEARCH" && displayedApps.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No matching apps found", style = tokens.typography.bodyMedium, color = tokens.colors.textSecondary)
                            }
                        }

                        modeKey == "SEARCH" || modeKey == DrawerMode.VERTICAL_GRID -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(4),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(displayedApps, key = { it.appKey }) { app ->
                                        AppIconTile(
                                            app = app,
                                            settings = state.settings,
                                            iconCache = viewModel.iconCache,
                                            onTap = {
                                                viewModel.launchApp(app)
                                                onClose()
                                            },
                                            onLongPress = { longPressedApp = it },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                                if (state.searchQuery.isBlank()) {
                                    AZScrubber(
                                        onLetterSelected = { letter ->
                                            val idx = displayedApps.indexOfFirst { it.displayLabel.firstOrNull()?.uppercaseChar() == letter }
                                            if (idx >= 0) scope.launch { gridState.scrollToItem(idx) }
                                        },
                                        modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 12.dp)
                                    )
                                }
                            }
                        }

                        modeKey == DrawerMode.CATEGORIZED -> {
                            NoScrollCategoryDrawerView(
                                categorizedApps = state.categorizedApps,
                                settings = state.settings,
                                iconCache = viewModel.iconCache,
                                onLaunchApp = { app ->
                                    viewModel.launchApp(app)
                                    onClose()
                                },
                                onLongPressApp = { longPressedApp = it }
                            )
                        }

                        modeKey == DrawerMode.MINIMAL_LIST -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(displayedApps, key = { it.appKey }) { app ->
                                        Row(
                                            modifier = Modifier
                                                .animateItem()
                                                .fillMaxWidth()
                                                .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                                                .omniPressScale(0.97f) {
                                                    viewModel.launchApp(app)
                                                    onClose()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AppIconTile(
                                                app = app,
                                                settings = state.settings,
                                                iconCache = viewModel.iconCache,
                                                baseIconSize = 38.dp,
                                                showLabel = false,
                                                onTap = {
                                                    viewModel.launchApp(app)
                                                    onClose()
                                                },
                                                onLongPress = { longPressedApp = it }
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(app.displayLabel, color = tokens.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(app.category.displayName.uppercase(), color = tokens.colors.textSecondary, fontSize = 10.sp, letterSpacing = 0.9.sp)
                                            }
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tokens.colors.textTertiary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                AZScrubber(
                                    onLetterSelected = { letter ->
                                        val idx = displayedApps.indexOfFirst { it.displayLabel.firstOrNull()?.uppercaseChar() == letter }
                                        if (idx >= 0) scope.launch { listState.scrollToItem(idx) }
                                    },
                                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 12.dp)
                                )
                            }
                        }

                        modeKey == DrawerMode.HORIZONTAL_PAGED -> {
                            val pages = remember(displayedApps) { displayedApps.chunked(20).ifEmpty { listOf(emptyList()) } }
                            val pagerState = rememberPagerState(pageCount = { pages.size })
                            Column(modifier = Modifier.fillMaxSize()) {
                                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(pages[page], key = { it.appKey }) { app ->
                                            AppIconTile(
                                                app = app,
                                                settings = state.settings,
                                                iconCache = viewModel.iconCache,
                                                onTap = {
                                                    viewModel.launchApp(app)
                                                    onClose()
                                                },
                                                onLongPress = { longPressedApp = it }
                                            )
                                        }
                                    }
                                }
                                if (pages.size > 1) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                                        repeat(pages.size) { index ->
                                            val isCurrent = pagerState.currentPage == index
                                            val dotWidth by animateDpAsState(
                                                targetValue = if (isCurrent) 20.dp else 6.dp,
                                                animationSpec = OmniMotion.snappySpring(),
                                                label = "drawerPageDot"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .height(6.dp)
                                                    .width(dotWidth)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isCurrent) tokens.colors.accent
                                                        else tokens.colors.textSecondary.copy(alpha = 0.30f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bottom-Anchored One-Hand Search Bar (matches 03 — NO-SCROLL DRAWER)
            DrawerGlassSearchCapsule(
                query = state.searchQuery,
                focusOnOpen = focusSearchOnOpen,
                onQueryChange = viewModel::onQueryChange,
                onClear = viewModel::clearSearch,
                onSubmitSearch = {
                    val topApp = displayedApps.firstOrNull()
                    if (topApp != null) {
                        viewModel.launchApp(topApp)
                        handleClose()
                    } else if (state.searchQuery.isNotBlank()) {
                        viewModel.openWebSearch(state.searchQuery)
                    }
                },
                results = state.searchResults,
                onShortcutClick = viewModel::launchShortcut,
                onDialContact = viewModel::dialContact,
                onSmsContact = viewModel::smsContact,
                onWhatsappContact = viewModel::whatsappContact,
                onSystemActionClick = viewModel::executeSystemAction,
                onWebSearchClick = viewModel::openWebSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
    }

    longPressedApp?.let { targetApp ->
        Dialog(onDismissRequest = { longPressedApp = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = tokens.radii.sheet, strong = true, accentBorder = true)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppIconTile(
                        app = targetApp,
                        settings = state.settings,
                        iconCache = viewModel.iconCache,
                        baseIconSize = 46.dp,
                        showLabel = false,
                        onTap = {},
                        onLongPress = {}
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetApp.displayLabel,
                            style = tokens.typography.titleMedium,
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${targetApp.category.displayName} · Pin to Home or Dock",
                            style = tokens.typography.bodyMedium,
                            color = tokens.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OmniButton(
                    label = "Add to Home Screen",
                    icon = Icons.Rounded.AddToHomeScreen,
                    style = OmniButtonStyle.PRIMARY,
                    onClick = {
                        onAddAppToHome(targetApp)
                        longPressedApp = null
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OmniButton(
                    label = "Pin / Unpin in Dock",
                    icon = Icons.Rounded.SpaceDashboard,
                    style = OmniButtonStyle.SECONDARY,
                    onClick = {
                        onTogglePinToDock(targetApp)
                        longPressedApp = null
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OmniButton(
                    label = "Cancel",
                    style = OmniButtonStyle.GHOST,
                    onClick = { longPressedApp = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DrawerIconCapsule(icon: ImageVector, contentDescription: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
            .omniPressScale(0.94f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun DrawerGlassSearchCapsule(
    query: String,
    focusOnOpen: Boolean = false,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmitSearch: () -> Unit = {},
    results: List<SearchResult>,
    onShortcutClick: (SearchResult.Shortcut) -> Unit,
    onDialContact: (String) -> Unit = {},
    onSmsContact: (String) -> Unit = {},
    onWhatsappContact: (String) -> Unit = {},
    onSystemActionClick: (String) -> Unit = {},
    onWebSearchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val capsuleInteraction = remember { MutableInteractionSource() }
    LaunchedEffect(focusOnOpen) {
        if (focusOnOpen) {
            delay(120)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }
    val mathResults = remember(results) { results.filterIsInstance<SearchResult.MathOrUnit>() }
    val shortcutResults = remember(results) { results.filterIsInstance<SearchResult.Shortcut>() }
    val contactResults = remember(results) { results.filterIsInstance<SearchResult.Contact>() }
    val systemActions = remember(results) { results.filterIsInstance<SearchResult.SystemAction>() }
    val needsContactsPermission = remember(results) { results.any { it is SearchResult.ContactsPermissionNeeded } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Instant results appear ABOVE the bottom search bar so the keyboard never hides them
        mathResults.firstOrNull()?.let { math ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true, accentBorder = true)
                    .omniPressScale(0.97f) { clipboard.setText(AnnotatedString(math.formattedAnswer)) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(math.expression, color = tokens.colors.textSecondary, fontSize = 11.sp)
                    Text("= ${math.formattedAnswer}", color = tokens.colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = tokens.colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }

        if (shortcutResults.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shortcutResults.take(4), key = { "${it.packageName}:${it.shortcut.id}" }) { sc ->
                    Row(
                        modifier = Modifier
                            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                            .omniPressScale(0.97f) { onShortcutClick(sc) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Shortcut, contentDescription = null, tint = tokens.colors.accentSecondary, modifier = Modifier.size(14.dp))
                        Text(sc.label, color = tokens.colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (systemActions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(systemActions.take(4), key = { it.actionId }) { act ->
                    Row(
                        modifier = Modifier
                            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                            .omniPressScale(0.97f) { onSystemActionClick(act.actionId) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(14.dp))
                        Text(act.title, color = tokens.colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (contactResults.isNotEmpty()) {
            contactResults.take(3).forEach { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.match.displayName, color = tokens.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.match.phoneNumber, color = tokens.colors.textSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = { onDialContact(c.match.phoneNumber) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call", tint = Color(0xFF66BB6A), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onSmsContact(c.match.phoneNumber) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = tokens.colors.accent, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onWhatsappContact(c.match.phoneNumber) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp", tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (needsContactsPermission && query.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = tokens.colors.accentSecondary, modifier = Modifier.size(16.dp))
                Text(
                    "Grant Contacts permission in Settings to search people",
                    color = tokens.colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2
                )
            }
        }

        if (query.isNotBlank() && mathResults.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                    .omniPressScale(0.97f) { onWebSearchClick(query) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(16.dp))
                Text("Search web for \"$query\"", color = tokens.colors.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                .clickable(interactionSource = capsuleInteraction, indication = null) {
                    runCatching { focusRequester.requestFocus() }
                    keyboardController?.show()
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text("Search apps, math, units…", color = tokens.colors.textSecondary, fontSize = 13.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = tokens.colors.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(tokens.colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (query.isNotEmpty()) {
                OmniIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    onClick = onClear,
                    tint = tokens.colors.textPrimary,
                    iconSize = 18.dp
                )
            }
        }
    }
}

@Composable
private fun SmartAccessStrip(
    predictions: List<AiAppPrediction>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onAppTap: (AppInfo) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val dotAlpha = if (tokens.motion.reducedMotion) {
        1f
    } else {
        val pulse = rememberInfiniteTransition(label = "aiDot")
        val a by pulse.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "dotAlpha"
        )
        a
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(tokens.colors.accent.copy(alpha = dotAlpha)))
            Text("SMART ACCESS · ON-DEVICE", color = tokens.colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(predictions.take(6), key = { "drawer_ai_${it.app.appKey}" }) { pred ->
                AppIconTile(
                    app = pred.app,
                    settings = settings,
                    iconCache = iconCache,
                    baseIconSize = 44.dp,
                    showLabel = true,
                    onTap = { onAppTap(pred.app) },
                    onLongPress = {}
                )
            }
        }
    }
}
