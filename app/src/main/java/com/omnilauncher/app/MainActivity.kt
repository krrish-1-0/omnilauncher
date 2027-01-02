package com.omnilauncher.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.omnilauncher.app.core.ai.OfflineAppClassifierAI
import com.omnilauncher.app.core.ai.OfflineHabitPredictorAI
import com.omnilauncher.app.core.backup.BackupRestoreManager
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.core.launcher.LauncherAppsManager
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.core.platform.ActionResult
import com.omnilauncher.app.core.security.BiometricAuthManager
import com.omnilauncher.app.core.security.LockAccessibilityService
import com.omnilauncher.app.core.system.DeviceControlManager
import com.omnilauncher.app.core.update.AppUpdateManager
import com.omnilauncher.app.core.usage.AppUsageTracker
import com.omnilauncher.app.core.wallpaper.WallpaperStudioManager
import com.omnilauncher.app.core.widgets.WidgetManagerHelper
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.data.repository.AppRepository
import com.omnilauncher.app.data.repository.FolderRepository
import com.omnilauncher.app.data.repository.HomeRepository
import com.omnilauncher.app.data.repository.ThemeRepository
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.ui.controls.QuickControlDeckScreen
import com.omnilauncher.app.ui.customizer.IconPackStudioScreen
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniBackdrop
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.ProvideOmniTheme
import com.omnilauncher.app.ui.design.components.OmniPageIndicator
import com.omnilauncher.app.ui.drawer.SmartAppDrawer
import com.omnilauncher.app.ui.gestures.EdgeRadialWheel
import com.omnilauncher.app.ui.gestures.GestureDetectorLayer
import com.omnilauncher.app.ui.gestures.RadialQuickAction
import com.omnilauncher.app.ui.home.AdaptiveDock
import com.omnilauncher.app.ui.home.DockAppPickerSheet
import com.omnilauncher.app.ui.home.HomeScreen
import com.omnilauncher.app.ui.home.HomeViewModel
import com.omnilauncher.app.ui.hub.FocusWidgetHub
import com.omnilauncher.app.ui.settings.BackupScreen
import com.omnilauncher.app.ui.settings.DeepCustomizationScreen
import com.omnilauncher.app.ui.settings.FeatureGuideScreen
import com.omnilauncher.app.ui.settings.GestureStudioScreen
import com.omnilauncher.app.ui.settings.HiddenSpaceScreen
import com.omnilauncher.app.ui.settings.SettingsScreen
import com.omnilauncher.app.ui.themestore.CustomThemeCreatorScreen
import com.omnilauncher.app.ui.themestore.ThemeHubScreen
import com.omnilauncher.app.ui.tour.AppTourOverlay
import com.omnilauncher.app.ui.transitions.pagerPageTransition
import com.omnilauncher.app.ui.update.UpdateAvailableDialog
import com.omnilauncher.app.ui.wallpaper.WallpaperStudioScreen
import com.omnilauncher.app.ui.wellbeing.DigitalWellbeingScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var themeRepository: ThemeRepository
    @Inject lateinit var homeRepository: HomeRepository
    @Inject lateinit var appRepository: AppRepository
    @Inject lateinit var launcherAppsManager: LauncherAppsManager
    @Inject lateinit var iconCache: IconCache
    @Inject lateinit var iconPackParser: IconPackParser
    @Inject lateinit var folderRepository: FolderRepository
    @Inject lateinit var widgetManagerHelper: WidgetManagerHelper
    @Inject lateinit var biometricAuthManager: BiometricAuthManager
    @Inject lateinit var deviceControlManager: DeviceControlManager
    @Inject lateinit var appUsageTracker: AppUsageTracker
    @Inject lateinit var wallpaperStudioManager: WallpaperStudioManager
    @Inject lateinit var backupRestoreManager: BackupRestoreManager
    @Inject lateinit var offlineAppClassifierAI: OfflineAppClassifierAI
    @Inject lateinit var offlineHabitPredictorAI: OfflineHabitPredictorAI
    @Inject lateinit var appUpdateManager: AppUpdateManager

    private val homeIntentFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val activeTheme by themeRepository.observeActiveTheme()
                .collectAsStateWithLifecycle(initialValue = ThemePackConfig.default())
            val allThemes by themeRepository.allThemes
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val settings by homeRepository.observeSettings()
                .collectAsStateWithLifecycle(initialValue = LauncherSettings())
            val hiddenApps by appRepository.observeHiddenApps()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val allHomeItems by homeRepository.observeHomeItems()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val updateUiState by appUpdateManager.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                homeRepository.migrateLegacyFavoritesIfNeeded()
                appUpdateManager.checkForUpdate(manual = false)
            }

            val persistedWidgetIds = remember(allHomeItems) {
                allHomeItems
                    .filter { it.itemType == HomeItemEntity.TYPE_WIDGET_STACK && it.appWidgetId != -1 }
                    .map { it.appWidgetId }
            }
            val pagerMapping = remember(settings.showFocusPage, settings.homePageCount) {
                HomeGridPolicy.pagerMapping(settings)
            }

            ProvideOmniTheme(
                themeConfig = activeTheme,
                settings = settings
            ) {
                val tokens = LocalOmniTokens.current
                val isDarkTheme = tokens.colors.isDark
                SideEffect {
                    enableEdgeToEdge(
                        statusBarStyle = if (isDarkTheme) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDarkTheme) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                    )
                }
                val navController = rememberNavController()
                var drawerOpen by rememberSaveable { mutableStateOf(false) }
                var drawerFocusSearch by rememberSaveable { mutableStateOf(false) }
                var pendingWidgetId by remember { mutableIntStateOf(-1) }
                var tourForcedOpen by rememberSaveable { mutableStateOf(false) }
                val showTour = !settings.hasCompletedTour || tourForcedOpen

                fun openDrawer(focusSearch: Boolean) {
                    drawerFocusSearch = focusSearch
                    drawerOpen = true
                }

                val widgetConfigureLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK && pendingWidgetId != -1) {
                        val idToSave = pendingWidgetId
                        lifecycleScope.launch(Dispatchers.IO) {
                            homeRepository.addWidgetStackItem(idToSave)
                        }
                    } else if (pendingWidgetId != -1) {
                        widgetManagerHelper.deleteAppWidgetId(pendingWidgetId)
                    }
                    pendingWidgetId = -1
                }

                val widgetPickerLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val widgetId = result.data?.getIntExtra(
                            AppWidgetManager.EXTRA_APPWIDGET_ID,
                            pendingWidgetId
                        ) ?: pendingWidgetId
                        if (widgetId != -1) {
                            val info = widgetManagerHelper.getWidgetInfo(widgetId)
                            if (info?.configure != null) {
                                val configIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                                    component = info.configure
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                                }
                                pendingWidgetId = widgetId
                                runCatching { widgetConfigureLauncher.launch(configIntent) }.onFailure {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        homeRepository.addWidgetStackItem(widgetId)
                                    }
                                    pendingWidgetId = -1
                                }
                            } else {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    homeRepository.addWidgetStackItem(widgetId)
                                }
                                pendingWidgetId = -1
                            }
                        }
                    } else if (pendingWidgetId != -1) {
                        widgetManagerHelper.deleteAppWidgetId(pendingWidgetId)
                        pendingWidgetId = -1
                    }
                }

                fun launchWidgetPicker() {
                    val newId = widgetManagerHelper.allocateAppWidgetId()
                    pendingWidgetId = newId
                    runCatching {
                        widgetPickerLauncher.launch(widgetManagerHelper.createWidgetPickerIntent(newId))
                    }.onFailure {
                        widgetManagerHelper.deleteAppWidgetId(newId)
                        pendingWidgetId = -1
                    }
                }

                val navEnterMs = if (tokens.motion.reducedMotion) 100 else 280
                val navExitMs = if (tokens.motion.reducedMotion) 90 else 220

                NavHost(
                    navController = navController,
                    startDestination = "launcher",
                    enterTransition = {
                        if (tokens.motion.reducedMotion) {
                            fadeIn(tween(navEnterMs))
                        } else {
                            slideInHorizontally(
                                animationSpec = tween(navEnterMs, easing = OmniMotion.EmphasizedDecelerate),
                                initialOffsetX = { it / 6 }
                            ) + fadeIn(tween(navEnterMs))
                        }
                    },
                    exitTransition = {
                        if (tokens.motion.reducedMotion) {
                            fadeOut(tween(navExitMs))
                        } else {
                            scaleOut(
                                targetScale = 0.96f,
                                animationSpec = tween(navExitMs, easing = OmniMotion.StandardCurve)
                            ) + fadeOut(tween(navExitMs))
                        }
                    },
                    popEnterTransition = {
                        if (tokens.motion.reducedMotion) {
                            fadeIn(tween(navEnterMs))
                        } else {
                            scaleIn(
                                initialScale = 0.96f,
                                animationSpec = tween(navEnterMs, easing = OmniMotion.EmphasizedDecelerate)
                            ) + fadeIn(tween(navEnterMs))
                        }
                    },
                    popExitTransition = {
                        if (tokens.motion.reducedMotion) {
                            fadeOut(tween(navExitMs))
                        } else {
                            slideOutHorizontally(
                                animationSpec = tween(navExitMs, easing = OmniMotion.EmphasizedAccelerate),
                                targetOffsetX = { it / 6 }
                            ) + fadeOut(tween(navExitMs))
                        }
                    }
                ) {
                    composable("launcher") {
                        val homeViewModel: HomeViewModel = hiltViewModel()
                        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                        val anchoredDockApps = remember(homeState.dockItems, homeState.appsByKey) {
                            homeState.dockItems.mapNotNull { homeState.appsByKey[it.refId] }
                        }
                        val pagerState = rememberPagerState(
                            initialPage = pagerMapping.firstHomePagerIndex,
                            pageCount = { pagerMapping.totalPagerPages }
                        )
                        val scope = rememberCoroutineScope()
                        val isOnHomePage = pagerMapping.isHomePage(pagerState.currentPage)
                        val currentHomePageIndex = pagerMapping.homePageForPager(pagerState.currentPage)

                        // Continuous scroll coordinates for spatial wallpaper parallax & anchored Liquid Glass dock
                        val rawPagerPosition = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, (pagerMapping.totalPagerPages - 1).coerceAtLeast(0).toFloat())
                        val totalScrollSpan = (pagerMapping.totalPagerPages - 1).coerceAtLeast(1).toFloat()
                        val wallpaperScrollFraction = (rawPagerPosition / totalScrollSpan).coerceIn(0f, 1f)
                        val homeChromeFraction = if (pagerMapping.showFocusPage) {
                            rawPagerPosition.coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        val continuousHomePagePosition = (rawPagerPosition - pagerMapping.firstHomePagerIndex)
                            .coerceIn(0f, (pagerMapping.homePageCount - 1).coerceAtLeast(0).toFloat())

                        // Depth scale & dim choreography behind App Drawer
                        val homeDepthScale by animateFloatAsState(
                            targetValue = if (drawerOpen && !tokens.motion.reducedMotion) 0.92f else 1f,
                            animationSpec = OmniMotion.fluidSpring(),
                            label = "homeDepthScale"
                        )
                        val homeDepthDim by animateFloatAsState(
                            targetValue = if (drawerOpen) 0.36f else 0f,
                            animationSpec = tween(if (tokens.motion.reducedMotion) 90 else 220),
                            label = "homeDepthDim"
                        )

                        // Keep pager index valid if showFocusPage or homePageCount changes
                        LaunchedEffect(pagerMapping.totalPagerPages, pagerMapping.firstHomePagerIndex) {
                            if (pagerState.currentPage >= pagerMapping.totalPagerPages) {
                                pagerState.scrollToPage(pagerMapping.firstHomePagerIndex)
                            }
                        }

                        LaunchedEffect(Unit) {
                            homeIntentFlow.collect {
                                drawerOpen = false
                                pagerState.animateScrollToPage(pagerMapping.firstHomePagerIndex)
                            }
                        }

                        BackHandler(enabled = drawerOpen || pagerState.currentPage != pagerMapping.firstHomePagerIndex) {
                            when {
                                drawerOpen -> drawerOpen = false
                                pagerState.currentPage != pagerMapping.firstHomePagerIndex ->
                                    scope.launch { pagerState.animateScrollToPage(pagerMapping.firstHomePagerIndex) }
                            }
                        }

                        // Single root wallpaper + spatial scroll parallax + adaptive readability veil + Haze source
                        OmniBackdrop(
                            themeConfig = activeTheme,
                            settings = settings,
                            scrollFraction = wallpaperScrollFraction,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = homeDepthScale
                                        scaleY = homeDepthScale
                                    }
                            ) {
                                GestureDetectorLayer(
                                    enableVerticalSwipes = isOnHomePage && !homeState.isEditMode && !drawerOpen,
                                    onSwipeUp = { if (isOnHomePage && !drawerOpen) openDrawer(focusSearch = false) },
                                    onSwipeDown = {
                                        if (isOnHomePage && !drawerOpen) {
                                            when (settings.swipeDownAction.uppercase()) {
                                                "SEARCH" -> openDrawer(focusSearch = true)
                                                "CONTROLS" -> navController.navigate("quick_controls")
                                                "FLASHLIGHT" -> deviceControlManager.toggleFlashlightResult()
                                                "NONE" -> Unit
                                                else -> openDrawer(focusSearch = true)
                                            }
                                        }
                                    },
                                    onDoubleTap = {
                                        if (settings.doubleTapLockEnabled) {
                                            when (val res = LockAccessibilityService.lockScreenResult(this@MainActivity)) {
                                                is ActionResult.Success -> Unit
                                                is ActionResult.NeedsPermission -> Toast.makeText(this@MainActivity, res.message, Toast.LENGTH_LONG).show()
                                                is ActionResult.Unavailable -> Toast.makeText(this@MainActivity, res.reason, Toast.LENGTH_SHORT).show()
                                                is ActionResult.UnsupportedDevice -> Toast.makeText(this@MainActivity, res.reason, Toast.LENGTH_SHORT).show()
                                                is ActionResult.Failed -> Toast.makeText(this@MainActivity, res.reason, Toast.LENGTH_SHORT).show()
                                                ActionResult.Cancelled -> Unit
                                            }
                                        }
                                    },
                                    onPinchIn = {
                                        navController.navigate("hidden_space")
                                    }
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 1,
                                        flingBehavior = PagerDefaults.flingBehavior(
                                            state = pagerState,
                                            snapPositionalThreshold = 0.28f,
                                            snapAnimationSpec = OmniMotion.fluidSpring<Float>()
                                        ),
                                        modifier = Modifier.fillMaxSize(),
                                        userScrollEnabled = !drawerOpen
                                    ) { page ->
                                        val effectiveTransition = if (tokens.motion.reducedMotion) "NONE" else settings.pageTransition
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .pagerPageTransition(
                                                    pagerState = pagerState,
                                                    page = page,
                                                    transitionType = effectiveTransition
                                                )
                                        ) {
                                            if (pagerMapping.isFocusPage(page)) {
                                                FocusWidgetHub(
                                                    focusModeEnabled = settings.focusModeEnabled,
                                                    widgetManagerHelper = widgetManagerHelper,
                                                    stackedWidgetIds = persistedWidgetIds,
                                                    quickTasksJson = settings.quickTasksJson,
                                                    onQuickTasksJsonChange = { jsonStr ->
                                                        lifecycleScope.launch {
                                                            homeRepository.updateSettings { it.copy(quickTasksJson = jsonStr) }
                                                        }
                                                    },
                                                    onToggleFocusMode = { enabled ->
                                                        lifecycleScope.launch {
                                                            homeRepository.updateSettings { it.copy(focusModeEnabled = enabled) }
                                                        }
                                                    },
                                                    onAddWidget = { launchWidgetPicker() },
                                                    onRemoveWidget = { id ->
                                                        widgetManagerHelper.deleteAppWidgetId(id)
                                                        lifecycleScope.launch(Dispatchers.IO) {
                                                            homeRepository.removeWidgetStackItem(id)
                                                        }
                                                    },
                                                    onOpenSettings = { navController.navigate("settings") },
                                                    onOpenThemeHub = { navController.navigate("theme_hub") },
                                                    showHelpDots = settings.showHelpDots
                                                )
                                            } else {
                                                HomeScreen(
                                                    pageIndex = pagerMapping.homePageForPager(page),
                                                    homePageCount = pagerMapping.homePageCount,
                                                    showFocusChip = pagerMapping.showFocusPage,
                                                    onSelectHomePage = { targetHomeIdx ->
                                                        scope.launch {
                                                            pagerState.animateScrollToPage(
                                                                pagerMapping.pagerForHomePage(targetHomeIdx)
                                                            )
                                                        }
                                                    },
                                                    onOpenFocusHub = {
                                                        val focusIdx = pagerMapping.focusPagerIndex
                                                        if (focusIdx != null) {
                                                            scope.launch { pagerState.animateScrollToPage(focusIdx) }
                                                        } else {
                                                            navController.navigate("wellbeing")
                                                        }
                                                    },
                                                    onOpenDrawer = { openDrawer(focusSearch = false) },
                                                    onOpenSearch = { openDrawer(focusSearch = true) },
                                                    onOpenThemeHub = { navController.navigate("theme_hub") },
                                                    onOpenCustomCreator = { navController.navigate("theme_creator") },
                                                    onOpenSettings = { navController.navigate("settings") },
                                                    onOpenDeepCustomization = { navController.navigate("deep_customization") },
                                                    onOpenIconStudio = { navController.navigate("icon_studio") },
                                                    onOpenQuickControls = { navController.navigate("quick_controls") },
                                                    onAddWidget = { launchWidgetPicker() },
                                                    showBottomChrome = false,
                                                    viewModel = homeViewModel
                                                )
                                            }
                                        }
                                    }
                                }

                                // Globally anchored Liquid Glass Page Scrubber + AdaptiveDock
                                // Stays rock-solid across Home pages and glides away smoothly on Focus Hub
                                if (homeChromeFraction > 0.01f) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = homeChromeFraction
                                                translationY = (1f - homeChromeFraction) * 140f * density
                                                val sc = lerp(0.94f, 1f, homeChromeFraction)
                                                scaleX = sc
                                                scaleY = sc
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            OmniPageIndicator(
                                                pageCount = pagerMapping.homePageCount,
                                                currentPage = currentHomePageIndex,
                                                scrollPosition = continuousHomePagePosition,
                                                showFocusChip = pagerMapping.showFocusPage,
                                                isEditMode = homeState.isEditMode,
                                                canAddPage = pagerMapping.homePageCount < HomeGridPolicy.MAX_PAGES,
                                                onSelectPage = { targetHomeIdx ->
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(
                                                            pagerMapping.pagerForHomePage(targetHomeIdx)
                                                        )
                                                    }
                                                },
                                                onOpenFocusHub = {
                                                    val focusIdx = pagerMapping.focusPagerIndex
                                                    if (focusIdx != null) {
                                                        scope.launch { pagerState.animateScrollToPage(focusIdx) }
                                                    } else {
                                                        navController.navigate("wellbeing")
                                                    }
                                                },
                                                onAddPage = {
                                                    val newIdx = homeViewModel.addNewHomePage()
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(
                                                            pagerMapping.pagerForHomePage(newIdx)
                                                        )
                                                    }
                                                }
                                            )
                                        }

                                        AdaptiveDock(
                                            dockApps = anchoredDockApps,
                                            settings = homeState.settings,
                                            iconCache = homeViewModel.iconCache,
                                            batteryPercent = homeState.batteryPercent,
                                            onOpenDrawer = { openDrawer(focusSearch = false) },
                                            onOpenSearch = { openDrawer(focusSearch = true) },
                                            onOpenQuickControls = { navController.navigate("quick_controls") },
                                            onTapApp = { homeViewModel.launchApp(it) },
                                            onLongPressApp = { homeViewModel.openQuickAction(it) },
                                            onSwipeUpApp = {
                                                homeViewModel.handleSwipeUp(
                                                    it,
                                                    onOpenDrawer = { openDrawer(focusSearch = false) }
                                                )
                                            },
                                            isEditMode = homeState.isDockEditMode || homeState.isEditMode,
                                            onToggleDockEdit = { homeViewModel.toggleDockEditMode() },
                                            onAddDockApp = { homeViewModel.openDockAppPicker(null) },
                                            onReplaceDockApp = { homeViewModel.openDockAppPicker(it.appKey) },
                                            onRemoveDockApp = { homeViewModel.removeDockApp(it.appKey) },
                                            onMoveDockApp = { app, delta -> homeViewModel.moveDockApp(app.appKey, delta) }
                                        )
                                    }
                                }

                                if (homeState.isDockPickerOpen) {
                                    val replacingLabel = homeState.dockReplaceTargetKey?.let { key ->
                                        homeState.appsByKey[key]?.displayLabel
                                    }
                                    DockAppPickerSheet(
                                        allApps = homeState.apps,
                                        dockAppKeys = anchoredDockApps.map { it.appKey }.toSet(),
                                        replacingAppLabel = replacingLabel,
                                        iconCache = homeViewModel.iconCache,
                                        onSelectApp = { homeViewModel.addOrReplaceDockApp(it.appKey) },
                                        onDismiss = { homeViewModel.dismissDockAppPicker() }
                                    )
                                }
                            }

                            if (homeDepthDim > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = homeDepthDim))
                                )
                            }

                            if (!drawerOpen && isOnHomePage && !settings.edgeWheelSide.equals("OFF", ignoreCase = true)) {
                                EdgeRadialWheel(
                                    side = settings.edgeWheelSide,
                                    onActionSelected = { action ->
                                        when (action) {
                                            RadialQuickAction.SEARCH -> openDrawer(focusSearch = true)
                                            RadialQuickAction.CAMERA -> runCatching {
                                                startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                                            }
                                            RadialQuickAction.NOTES -> {
                                                val focusIdx = pagerMapping.focusPagerIndex
                                                if (focusIdx != null) {
                                                    scope.launch { pagerState.animateScrollToPage(focusIdx) }
                                                }
                                            }
                                            RadialQuickAction.FAVORITES -> openDrawer(focusSearch = false)
                                            RadialQuickAction.SHORTCUTS -> navController.navigate("deep_customization")
                                            RadialQuickAction.VOICE -> {
                                                val voiceIntent = Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                val launched = runCatching { startActivity(voiceIntent) }.isSuccess
                                                if (!launched) {
                                                    val fallback = Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    if (runCatching { startActivity(fallback) }.isFailure) {
                                                        openDrawer(focusSearch = true)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            AnimatedVisibility(
                                visible = drawerOpen,
                                enter = if (tokens.motion.reducedMotion) {
                                    fadeIn(tween(tokens.motion.standardMs))
                                } else {
                                    slideInVertically(
                                        animationSpec = OmniMotion.fluidSpring(),
                                        initialOffsetY = { it / 3 }
                                    ) + scaleIn(
                                        initialScale = 0.95f,
                                        animationSpec = OmniMotion.fluidSpring()
                                    ) + fadeIn(tween(200))
                                },
                                exit = if (tokens.motion.reducedMotion) {
                                    fadeOut(tween(tokens.motion.standardMs))
                                } else {
                                    slideOutVertically(
                                        animationSpec = tween(220, easing = OmniMotion.EmphasizedAccelerate),
                                        targetOffsetY = { it / 3 }
                                    ) + scaleOut(
                                        targetScale = 0.96f,
                                        animationSpec = tween(200)
                                    ) + fadeOut(tween(180))
                                }
                            ) {
                                SmartAppDrawer(
                                    onClose = { drawerOpen = false },
                                    focusSearchOnOpen = drawerFocusSearch,
                                    onOpenHiddenSpace = {
                                        drawerOpen = false
                                        navController.navigate("hidden_space")
                                    },
                                    onOpenThemeHub = {
                                        drawerOpen = false
                                        navController.navigate("theme_hub")
                                    },
                                    onOpenSettings = {
                                        drawerOpen = false
                                        navController.navigate("settings")
                                    },
                                    onAutoFoldersClick = {
                                        drawerOpen = false
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            val allApps = appRepository.refreshInstalledApps()
                                            val reclassified = allApps.map { a ->
                                                a.copy(category = offlineAppClassifierAI.classify(a).category)
                                            }
                                            folderRepository.createAutoFoldersForAllApps(reclassified, homeRepository)
                                        }
                                    },
                                    onAddAppToHome = { app ->
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            homeRepository.addSingleAppToHomePage(
                                                appKey = app.appKey,
                                                pageIndex = currentHomePageIndex,
                                                cols = settings.gridColumns
                                            )
                                        }
                                    },
                                    onTogglePinToDock = { app ->
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            homeRepository.togglePinToDock(
                                                appKey = app.appKey,
                                                maxDockIcons = settings.dockIconCount
                                            )
                                        }
                                    },
                                    showHelpDots = settings.showHelpDots
                                )
                            }

                            if (showTour) {
                                AppTourOverlay(
                                    keepHelpDotsEnabled = settings.showHelpDots,
                                    onToggleKeepHelpDots = { keep ->
                                        lifecycleScope.launch {
                                            homeRepository.updateSettings { it.copy(showHelpDots = keep) }
                                        }
                                    },
                                    onFinish = {
                                        tourForcedOpen = false
                                        lifecycleScope.launch {
                                            homeRepository.updateSettings { it.copy(hasCompletedTour = true) }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    composable("theme_hub") {
                        ThemeHubScreen(
                            onBack = { navController.popBackStack() },
                            onCreateCustomTheme = { navController.navigate("theme_creator") },
                            showHelpDots = settings.showHelpDots,
                            settings = settings,
                            onUpdateSettings = { updated ->
                                lifecycleScope.launch { homeRepository.applySettings(updated) }
                            }
                        )
                    }

                    composable("theme_creator") {
                        CustomThemeCreatorScreen(
                            themeRepository = themeRepository,
                            showHelpDots = settings.showHelpDots,
                            onBack = { navController.popBackStack() },
                            onSavedAndApplied = { navController.popBackStack() }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            settings = settings,
                            activeTheme = activeTheme,
                            themeCatalogCount = allThemes.size,
                            onUpdateSettings = { updated ->
                                lifecycleScope.launch { homeRepository.applySettings(updated) }
                            },
                            onOpenDeepCustomization = { navController.navigate("deep_customization") },
                            onOpenQuickControls = { navController.navigate("quick_controls") },
                            onOpenWellbeing = { navController.navigate("wellbeing") },
                            onOpenWallpaperStudio = { navController.navigate("wallpaper_studio") },
                            onOpenGestureStudio = { navController.navigate("gesture_studio") },
                            onOpenThemeHub = { navController.navigate("theme_hub") },
                            onOpenCustomThemeCreator = { navController.navigate("theme_creator") },
                            onOpenIconStudio = { navController.navigate("icon_studio") },
                            onOpenHiddenSpace = {
                                navController.navigate("hidden_space")
                            },
                            onOpenBackup = { navController.navigate("backup") },
                            onOpenFeatureGuide = { navController.navigate("feature_guide") },
                            onReplayTour = {
                                tourForcedOpen = true
                                navController.popBackStack("launcher", inclusive = false)
                            },
                            onCheckForUpdates = {
                                lifecycleScope.launch { appUpdateManager.checkForUpdate(manual = true) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("feature_guide") {
                        FeatureGuideScreen(
                            onBack = { navController.popBackStack() },
                            onOpenHomeEdit = { navController.popBackStack("launcher", inclusive = false) },
                            onOpenThemeHub = { navController.navigate("theme_hub") },
                            onOpenIconStudio = { navController.navigate("icon_studio") },
                            onOpenGestures = { navController.navigate("gesture_studio") },
                            onOpenFocusHub = { navController.navigate("wellbeing") },
                            onOpenHiddenSpace = { navController.navigate("hidden_space") },
                            onOpenSearch = {
                                navController.popBackStack("launcher", inclusive = false)
                                openDrawer(focusSearch = true)
                            },
                            onOpenBackup = { navController.navigate("backup") },
                            onCheckForUpdates = {
                                lifecycleScope.launch { appUpdateManager.checkForUpdate(manual = true) }
                            }
                        )
                    }

                    composable("quick_controls") {
                        QuickControlDeckScreen(
                            deviceControlManager = deviceControlManager,
                            focusModeEnabled = settings.focusModeEnabled,
                            onToggleFocusMode = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(focusModeEnabled = enabled) } }
                            },
                            onOpenWellbeing = { navController.navigate("wellbeing") },
                            onOpenWallpaperStudio = { navController.navigate("wallpaper_studio") },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("wellbeing") {
                        val allApps by remember { appRepository.observeAllApps() }.collectAsStateWithLifecycle(initialValue = emptyList())
                        val labelsByPkg = remember(allApps) { allApps.associate { it.packageName to it.displayLabel } }
                        DigitalWellbeingScreen(
                            usageTracker = appUsageTracker,
                            appLabelsByPkg = labelsByPkg,
                            focusModeEnabled = settings.focusModeEnabled,
                            monochromeIcons = settings.monochromeIcons,
                            onToggleFocusMode = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(focusModeEnabled = enabled) } }
                            },
                            onToggleMonochrome = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(monochromeIcons = enabled) } }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("wallpaper_studio") {
                        WallpaperStudioScreen(
                            wallpaperStudioManager = wallpaperStudioManager,
                            allThemes = allThemes,
                            dynamicMaterialYouEnabled = settings.dynamicMaterialYou,
                            onToggleDynamicMaterialYou = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(dynamicMaterialYou = enabled) } }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("gesture_studio") {
                        GestureStudioScreen(
                            settings = settings,
                            onUpdateSwipeDownAction = { action ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(swipeDownAction = action) } }
                            },
                            onToggleDoubleTapLock = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(doubleTapLockEnabled = enabled) } }
                            },
                            onToggleEdgeRadial = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(edgeWheelSide = if (enabled) "RIGHT" else "OFF") } }
                            },
                            onUpdateEdgeWheelSide = { side ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(edgeWheelSide = side) } }
                            },
                            onToggleGyroParallax = { enabled ->
                                lifecycleScope.launch { homeRepository.updateSettings { it.copy(gyroParallaxEnabled = enabled) } }
                            },
                            onTestFlashlight = { deviceControlManager.toggleFlashlight() },
                            onTestQuickControls = { navController.navigate("quick_controls") },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("deep_customization") {
                        DeepCustomizationScreen(
                            settings = settings,
                            onApplySettings = { updated ->
                                lifecycleScope.launch { homeRepository.applySettings(updated) }
                            },
                            onReplayTour = {
                                tourForcedOpen = true
                                navController.popBackStack("launcher", inclusive = false)
                            },
                            onResetDefaults = {
                                lifecycleScope.launch { homeRepository.applySettings(LauncherSettings(hasCompletedTour = true)) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("icon_studio") {
                        val installedApps by appRepository.observeVisibleApps().collectAsStateWithLifecycle(initialValue = emptyList())
                        IconPackStudioScreen(
                            settings = settings,
                            sampleApps = installedApps,
                            iconCache = iconCache,
                            iconPackParser = iconPackParser,
                            onUpdateSettings = { updated ->
                                lifecycleScope.launch { homeRepository.applySettings(updated) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("hidden_space") {
                        val visibleApps by appRepository.observeVisibleApps().collectAsStateWithLifecycle(initialValue = emptyList())
                        HiddenSpaceScreen(
                            hiddenApps = hiddenApps,
                            biometricAuthManager = biometricAuthManager,
                            onLaunchApp = { appRepository.launchApp(it) },
                            onUnhideApp = { app ->
                                lifecycleScope.launch { appRepository.setAppHidden(app, false) }
                            },
                            onBack = { navController.popBackStack() },
                            alreadyAuthenticated = true,
                            iconCache = iconCache,
                            visibleApps = visibleApps,
                            onHideApp = { app ->
                                lifecycleScope.launch { appRepository.setAppHidden(app, true) }
                            }
                        )
                    }

                    composable("backup") {
                        BackupScreen(
                            backupRestoreManager = backupRestoreManager,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                UpdateAvailableDialog(
                    state = updateUiState,
                    onDownloadAndInstall = { manifest ->
                        lifecycleScope.launch { appUpdateManager.downloadAndInstall(manifest) }
                    },
                    onTriggerInstall = { apkFile, manifest ->
                        appUpdateManager.triggerInstall(apkFile, manifest)
                    },
                    onTriggerLegacyInstall = { apkFile, manifest ->
                        appUpdateManager.triggerLegacySystemInstaller(apkFile, manifest)
                    },
                    onOpenInstallPermissionSettings = {
                        appUpdateManager.openInstallPermissionSettings()
                    },
                    onDismiss = {
                        appUpdateManager.dismiss()
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetManagerHelper.startListening()
    }

    override fun onResume() {
        super.onResume()
        appUpdateManager.onResumeHost()
        lifecycleScope.launch {
            appUpdateManager.checkForUpdate(manual = false)
        }
    }

    override fun onStop() {
        super.onStop()
        widgetManagerHelper.stopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.ACTION_MAIN == intent.action && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeIntentFlow.tryEmit(Unit)
        }
    }
}
