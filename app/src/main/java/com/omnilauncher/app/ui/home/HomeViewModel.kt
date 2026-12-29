package com.omnilauncher.app.ui.home

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.omnilauncher.app.core.system.DeviceControlManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.omnilauncher.app.core.ai.AiAppPrediction
import com.omnilauncher.app.core.ai.OfflineAppClassifierAI
import com.omnilauncher.app.core.ai.OfflineHabitPredictorAI
import com.omnilauncher.app.core.glance.CalendarGlanceReader
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.core.launcher.LauncherAppsManager
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.core.notifications.OmniNotificationListener
import com.omnilauncher.app.core.security.BiometricAuthManager
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.data.repository.AppRepository
import com.omnilauncher.app.data.repository.FolderRepository
import com.omnilauncher.app.data.repository.HomeRepository
import com.omnilauncher.app.data.repository.ThemeRepository
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.ui.folders.FolderIconSelection
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
data class SwipeUpActionPayload(val type: String, val target: String = "")

@Immutable
data class NowPlayingState(
    val title: String,
    val artist: String,
    val isPlaying: Boolean
)

@Immutable
data class CalendarEventState(
    val title: String,
    val timeLabel: String
)

private data class HomeOverlayState(
    val openFolderId: String? = null,
    val iconPackFolderId: String? = null,
    val quickActionApp: AppInfo? = null,
    val addToFolderApp: AppInfo? = null,
    val editingApp: AppInfo? = null,
    val isThemeStudioOpen: Boolean = false,
    val isQuickThemeStripOpen: Boolean = false,
    val isEditMode: Boolean = false,
    val isDockEditMode: Boolean = false,
    val isDockPickerOpen: Boolean = false,
    val dockReplaceTargetKey: String? = null,
    val addAppsDialogPage: Int? = null,
    val batteryPercent: Int = 100,
    val lastRemovedItem: HomeItemEntity? = null
)

private data class HomeLivePillsState(
    val nowPlaying: NowPlayingState? = null,
    val nextEvent: CalendarEventState? = null
)

@Immutable
data class HomeUiState(
    val apps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val aiPredictedApps: List<AiAppPrediction> = emptyList(),
    val gridItems: List<HomeItemEntity> = emptyList(),
    val gridItemsByPage: Map<Int, List<HomeItemEntity>> = emptyMap(),
    val homePageCount: Int = 2,
    val dockItems: List<HomeItemEntity> = emptyList(),
    val folders: List<FolderWithApps> = emptyList(),
    val foldersById: Map<String, FolderWithApps> = emptyMap(),
    val settings: LauncherSettings = LauncherSettings(),
    val activeTheme: ThemePackConfig = ThemePackConfig.default(),
    val allThemes: List<ThemePackConfig> = emptyList(),
    val openFolderId: String? = null,
    val iconPackFolderId: String? = null,
    val quickActionApp: AppInfo? = null,
    val addToFolderApp: AppInfo? = null,
    val editingApp: AppInfo? = null,
    val isThemeStudioOpen: Boolean = false,
    val isQuickThemeStripOpen: Boolean = false,
    val isEditMode: Boolean = false,
    val isDockEditMode: Boolean = false,
    val isDockPickerOpen: Boolean = false,
    val dockReplaceTargetKey: String? = null,
    val addAppsDialogPage: Int? = null,
    val nowPlaying: NowPlayingState? = null,
    val nextEvent: CalendarEventState? = null,
    val batteryPercent: Int = 100,
    val lastRemovedItem: HomeItemEntity? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val appRepository: AppRepository,
    val folderRepository: FolderRepository,
    val homeRepository: HomeRepository,
    val themeRepository: ThemeRepository,
    val launcherAppsManager: LauncherAppsManager,
    val iconCache: IconCache,
    val iconPackParser: IconPackParser,
    val biometricAuthManager: BiometricAuthManager,
    val offlineAppClassifierAI: OfflineAppClassifierAI,
    val offlineHabitPredictorAI: OfflineHabitPredictorAI,
    private val calendarGlanceReader: CalendarGlanceReader,
    private val deviceControlManager: DeviceControlManager,
    private val json: Json
) : ViewModel() {

    private val overlayState = MutableStateFlow(HomeOverlayState())
    private val livePillsState = MutableStateFlow(HomeLivePillsState())
    private val aiTick = MutableStateFlow(0L)

    private val _biometricUnlockRequests = MutableSharedFlow<AppInfo>(extraBufferCapacity = 4)
    val biometricUnlockRequests: SharedFlow<AppInfo> = _biometricUnlockRequests.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        appRepository.observeVisibleApps(),
        folderRepository.observeFoldersWithApps(),
        homeRepository.observeHomeItems(),
        homeRepository.observeSettings(),
        themeRepository.observeActiveTheme(),
        themeRepository.allThemes,
        overlayState,
        livePillsState,
        aiTick
    ) { vals ->
        @Suppress("UNCHECKED_CAST")
        val apps = vals[0] as List<AppInfo>
        @Suppress("UNCHECKED_CAST")
        val folders = vals[1] as List<FolderWithApps>
        @Suppress("UNCHECKED_CAST")
        val homeItems = vals[2] as List<HomeItemEntity>
        val settings = vals[3] as LauncherSettings
        val activeTheme = vals[4] as ThemePackConfig
        @Suppress("UNCHECKED_CAST")
        val allThemes = vals[5] as List<ThemePackConfig>
        val overlay = vals[6] as HomeOverlayState
        val pills = vals[7] as HomeLivePillsState

        val predictions = offlineHabitPredictorAI.predictTopApps(apps, limit = 5)
        val gridOnly = homeItems.filter { !it.isDockItem && it.itemType != HomeItemEntity.TYPE_WIDGET_STACK }
        val byPage = gridOnly.groupBy { it.pageIndex.coerceAtLeast(0) }
        val pageCount = HomeGridPolicy.pageCount(settings)

        HomeUiState(
            apps = apps,
            appsByKey = apps.associateBy { it.appKey },
            aiPredictedApps = predictions,
            gridItems = gridOnly,
            gridItemsByPage = byPage,
            homePageCount = pageCount,
            dockItems = homeItems.filter { it.isDockItem }.sortedBy { it.dockPosition },
            folders = folders,
            foldersById = folders.associateBy { it.folder.folderId },
            settings = settings,
            activeTheme = activeTheme,
            allThemes = allThemes,
            openFolderId = overlay.openFolderId,
            iconPackFolderId = overlay.iconPackFolderId,
            quickActionApp = overlay.quickActionApp,
            addToFolderApp = overlay.addToFolderApp,
            editingApp = overlay.editingApp,
            isThemeStudioOpen = overlay.isThemeStudioOpen,
            isQuickThemeStripOpen = overlay.isQuickThemeStripOpen,
            isEditMode = overlay.isEditMode,
            isDockEditMode = overlay.isDockEditMode,
            isDockPickerOpen = overlay.isDockPickerOpen,
            dockReplaceTargetKey = overlay.dockReplaceTargetKey,
            addAppsDialogPage = overlay.addAppsDialogPage,
            nowPlaying = pills.nowPlaying,
            nextEvent = pills.nextEvent,
            batteryPercent = overlay.batteryPercent,
            lastRemovedItem = overlay.lastRemovedItem
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HomeUiState())

    init {
        refreshBattery()
        viewModelScope.launch(Dispatchers.IO) {
            offlineHabitPredictorAI.importJson(homeRepository.getHabitAiJson())
            aiTick.value = System.currentTimeMillis()
            themeRepository.refreshThemes()
            val apps = appRepository.refreshInstalledApps()
            homeRepository.seedInitialHomeIfEmpty(apps)
        }
        viewModelScope.launch {
            OmniNotificationListener.nowPlaying.collect { media ->
                val mapped = media?.let {
                    NowPlayingState(title = it.title, artist = it.artist, isPlaying = it.isPlaying)
                }
                livePillsState.update { it.copy(nowPlaying = mapped) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val event = runCatching { calendarGlanceReader.getNextEvent() }.getOrNull()
                val mapped = event?.let {
                    CalendarEventState(title = it.title, timeLabel = it.timeLabel)
                }
                livePillsState.update { it.copy(nextEvent = mapped) }
                delay(60_000L)
            }
        }
    }

    fun refreshBattery() {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) {
            overlayState.update { it.copy(batteryPercent = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)) }
        }
    }

    fun launchApp(app: AppInfo, bypassLock: Boolean = false) {
        if (uiState.value.isEditMode) return
        if (app.isLocked && !bypassLock) {
            _biometricUnlockRequests.tryEmit(app)
            return
        }
        offlineHabitPredictorAI.recordLaunch(app.appKey)
        aiTick.value = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.saveHabitAiJson(offlineHabitPredictorAI.exportJson())
        }
        appRepository.launchApp(app)
    }

    fun handleSwipeUp(app: AppInfo, onOpenDrawer: () -> Unit, onOpenSearch: () -> Unit = onOpenDrawer) {
        val raw = app.swipeUpActionJson
        if (raw.isNullOrBlank()) {
            onOpenDrawer()
            return
        }
        val payload = runCatching { json.decodeFromString<SwipeUpActionPayload>(raw) }.getOrNull()
        when (payload?.type?.uppercase()) {
            "LAUNCH_APP" -> {
                val target = uiState.value.appsByKey[payload.target]
                if (target != null) launchApp(target) else onOpenDrawer()
            }
            "SEARCH" -> onOpenSearch()
            "CAMERA" -> runCatching {
                context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "FLASHLIGHT" -> {
                deviceControlManager.toggleFlashlightResult()
            }
            else -> onOpenDrawer()
        }
    }

    fun createAiAutoFoldersForAllApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val allApps = uiState.value.apps.ifEmpty { appRepository.refreshInstalledApps() }
            if (allApps.isEmpty()) return@launch
            val aiReclassified = allApps.map { app ->
                val result = offlineAppClassifierAI.classify(app)
                app.copy(category = result.category)
            }
            folderRepository.createAutoFoldersForAllApps(aiReclassified, homeRepository)
        }
    }

    fun updateFolderIcon(folderId: String, selection: FolderIconSelection) {
        viewModelScope.launch {
            val folder = uiState.value.foldersById[folderId]?.folder ?: return@launch
            folderRepository.updateFolder(
                folder.copy(
                    coverIconPreset = selection.preset?.name,
                    coverTintHex = selection.tintHex,
                    coverIconStyle = selection.style.name,
                    coverIconPath = selection.customImageUri
                )
            )
            overlayState.update { it.copy(iconPackFolderId = null) }
        }
    }

    fun openFolder(folderId: String) { overlayState.update { it.copy(openFolderId = folderId) } }
    fun closeFolder() { overlayState.update { it.copy(openFolderId = null) } }
    fun openFolderIconPicker(folderId: String) { overlayState.update { it.copy(iconPackFolderId = folderId) } }
    fun closeFolderIconPicker() { overlayState.update { it.copy(iconPackFolderId = null) } }
    fun openQuickAction(app: AppInfo) { overlayState.update { it.copy(quickActionApp = app) } }
    fun dismissQuickAction() { overlayState.update { it.copy(quickActionApp = null) } }
    fun openAddToFolderPicker(app: AppInfo) { overlayState.update { it.copy(quickActionApp = null, addToFolderApp = app) } }
    fun dismissAddToFolderPicker() { overlayState.update { it.copy(addToFolderApp = null) } }
    fun openAppCustomizer(app: AppInfo) { overlayState.update { it.copy(quickActionApp = null, editingApp = app) } }
    fun closeAppCustomizer() { overlayState.update { it.copy(editingApp = null) } }
    fun setThemeStudioOpen(open: Boolean) { overlayState.update { it.copy(isThemeStudioOpen = open) } }
    fun setQuickThemeStripOpen(open: Boolean) { overlayState.update { it.copy(isQuickThemeStripOpen = open) } }
    fun setPageLayoutMode(pageIndex: Int, mode: String) {
        viewModelScope.launch {
            homeRepository.setPageLayoutMode(pageIndex, mode)
        }
    }

    fun setShowHomeAddButton(show: Boolean) {
        viewModelScope.launch {
            homeRepository.setShowHomeAddButton(show)
        }
    }

    fun setHomeLayoutMode(mode: String) {
        viewModelScope.launch {
            homeRepository.applySettings(uiState.value.settings.copy(homeLayoutMode = mode))
        }
    }

    fun countItemsAbovePageCount(targetCount: Int): Int {
        val safe = HomeGridPolicy.pageCount(targetCount)
        return uiState.value.gridItems.count { it.pageIndex >= safe }
    }

    fun setHomePageCount(count: Int): Boolean {
        val safe = HomeGridPolicy.pageCount(count)
        if (safe < uiState.value.homePageCount && countItemsAbovePageCount(safe) > 0) {
            // Guard against silent data loss when reducing page count while later pages have items
            return false
        }
        viewModelScope.launch {
            homeRepository.updateSettings { it.copy(homePageCount = safe) }
        }
        return true
    }

    fun toggleEditMode() { overlayState.update { it.copy(isEditMode = !it.isEditMode, isDockEditMode = false) } }
    fun setDockEditMode(enabled: Boolean) { overlayState.update { it.copy(isDockEditMode = enabled) } }
    fun toggleDockEditMode() { overlayState.update { it.copy(isDockEditMode = !it.isDockEditMode) } }
    fun openDockAppPicker(replaceAppKey: String? = null) {
        overlayState.update { it.copy(isDockPickerOpen = true, dockReplaceTargetKey = replaceAppKey) }
    }
    fun dismissDockAppPicker() {
        overlayState.update { it.copy(isDockPickerOpen = false, dockReplaceTargetKey = null) }
    }
    fun addOrReplaceDockApp(newAppKey: String) {
        val replaceKey = overlayState.value.dockReplaceTargetKey
        val maxSlots = uiState.value.settings.dockIconCount.coerceAtLeast(5)
        overlayState.update { it.copy(isDockPickerOpen = false, dockReplaceTargetKey = null) }
        viewModelScope.launch(Dispatchers.IO) {
            if (replaceKey != null) {
                homeRepository.replaceDockApp(replaceKey, newAppKey)
            } else {
                homeRepository.addAppToDock(newAppKey, maxSlots)
            }
        }
    }
    fun removeDockApp(appKey: String) {
        val removed = uiState.value.dockItems.firstOrNull { it.refId == appKey }
        overlayState.update { it.copy(lastRemovedItem = removed) }
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.removeAppFromDock(appKey)
        }
    }
    fun moveDockApp(appKey: String, delta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.moveDockApp(appKey, delta)
        }
    }
    fun openAddAppsDialog(pageIndex: Int) { overlayState.update { it.copy(addAppsDialogPage = pageIndex) } }
    fun dismissAddAppsDialog() { overlayState.update { it.copy(addAppsDialogPage = null) } }

    fun addNewHomePage(): Int {
        val next = HomeGridPolicy.pageCount(uiState.value.homePageCount + 1)
        viewModelScope.launch {
            homeRepository.updateSettings { it.copy(homePageCount = next) }
        }
        return next - 1
    }

    fun syncAppsForHomePage(selectedAppKeys: List<String>, pageIndex: Int) {
        val cols = HomeGridPolicy.clampColumns(uiState.value.settings.gridColumns)
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.syncAppsOnHomePage(selectedAppKeys, pageIndex, cols)
            overlayState.update { it.copy(addAppsDialogPage = null) }
        }
    }

    fun addAppToFolder(app: AppInfo, folderId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            folderRepository.addAppToFolder(folderId, app.appKey)
            overlayState.update { it.copy(addToFolderApp = null) }
        }
    }

    fun createNewFolderWithApp(app: AppInfo, title: String, pageIndex: Int = 0) {
        viewModelScope.launch(Dispatchers.IO) {
            val cols = HomeGridPolicy.clampColumns(uiState.value.settings.gridColumns)
            val pageItems = uiState.value.gridItemsByPage[pageIndex].orEmpty()
            val nextIndex = pageItems.size
            val gridX = nextIndex % cols
            val gridY = nextIndex / cols
            val folder = folderRepository.createFolder(
                title = title.trim().ifBlank { "Folder" },
                appKeys = listOf(app.appKey),
                pageIndex = pageIndex,
                gridX = gridX,
                gridY = gridY
            )
            homeRepository.placeFolderOnGrid(
                folderId = folder.folderId,
                pageIndex = pageIndex,
                gridX = gridX,
                gridY = gridY
            )
            overlayState.update { it.copy(addToFolderApp = null) }
        }
    }

    fun reorderGridItems(pageIndex: Int, fromIndex: Int, toIndex: Int) {
        val current = uiState.value.gridItemsByPage[pageIndex].orEmpty().toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        val cols = HomeGridPolicy.clampColumns(uiState.value.settings.gridColumns)
        viewModelScope.launch(Dispatchers.IO) {
            current.forEachIndexed { idx, item ->
                val gx = idx % cols
                val gy = idx / cols
                if (item.gridX != gx || item.gridY != gy) {
                    homeRepository.moveItem(item.itemId, pageIndex, gx, gy)
                }
            }
        }
    }

    fun moveGridItem(itemId: String, pageIndex: Int, delta: Int) {
        val current = uiState.value.gridItemsByPage[pageIndex].orEmpty().toMutableList()
        val fromIndex = current.indexOfFirst { it.itemId == itemId }
        if (fromIndex == -1) return
        val toIndex = (fromIndex + delta).coerceIn(0, current.lastIndex)
        if (toIndex == fromIndex) return

        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)

        val cols = HomeGridPolicy.clampColumns(uiState.value.settings.gridColumns)
        viewModelScope.launch(Dispatchers.IO) {
            current.forEachIndexed { idx, item ->
                val gx = idx % cols
                val gy = idx / cols
                if (item.gridX != gx || item.gridY != gy) {
                    homeRepository.moveItem(item.itemId, pageIndex, gx, gy)
                }
            }
        }
    }

    fun moveGridItemToPage(itemId: String, targetPage: Int) {
        val safeTarget = targetPage.coerceIn(0, HomeGridPolicy.MAX_PAGES - 1)
        val cols = HomeGridPolicy.clampColumns(uiState.value.settings.gridColumns)
        if (safeTarget + 1 > uiState.value.homePageCount) {
            viewModelScope.launch { homeRepository.updateSettings { it.copy(homePageCount = HomeGridPolicy.pageCount(safeTarget + 1)) } }
        }
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.moveItemToPage(itemId, safeTarget, cols)
        }
    }

    fun removeFromHome(itemId: String) {
        val removed = uiState.value.gridItems.firstOrNull { it.itemId == itemId }
        overlayState.update { it.copy(lastRemovedItem = removed) }
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.removeItem(itemId)
        }
    }

    fun undoRemoveFromHome() {
        val item = overlayState.value.lastRemovedItem ?: return
        overlayState.update { it.copy(lastRemovedItem = null) }
        viewModelScope.launch(Dispatchers.IO) {
            homeRepository.addHomeItem(item)
        }
    }

    fun clearLastRemovedItem() {
        overlayState.update { it.copy(lastRemovedItem = null) }
    }

    fun applyTheme(themeId: String) {
        viewModelScope.launch { themeRepository.applyTheme(themeId) }
    }

    fun cycleNextTheme() {
        val list = uiState.value.allThemes
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.themeId == uiState.value.activeTheme.themeId }
        val next = list[(curIdx + 1) % list.size]
        applyTheme(next.themeId)
    }

    fun renameFolder(folderId: String, newTitle: String) {
        viewModelScope.launch {
            val folder = uiState.value.foldersById[folderId]?.folder ?: return@launch
            folderRepository.updateFolder(folder.copy(title = newTitle))
        }
    }

    fun updateFolderApps(folderId: String, appKeys: List<String>) {
        viewModelScope.launch { folderRepository.setFolderApps(folderId, appKeys) }
    }

    fun changeFolderMode(folderId: String, mode: String) {
        viewModelScope.launch {
            val folder = uiState.value.foldersById[folderId]?.folder ?: return@launch
            folderRepository.updateFolder(folder.copy(displayMode = mode))
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            folderRepository.deleteFolder(folderId)
            homeRepository.removeItemByRef(folderId)
            closeFolder()
        }
    }

    fun toggleHideApp(app: AppInfo) {
        viewModelScope.launch { appRepository.setAppHidden(app, !app.isHidden); dismissQuickAction() }
    }

    fun toggleLockApp(app: AppInfo) {
        viewModelScope.launch { appRepository.setAppLocked(app, !app.isLocked); dismissQuickAction() }
    }

    fun dispatchMediaKey(keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    fun updateSettings(settings: LauncherSettings) {
        viewModelScope.launch { homeRepository.applySettings(settings) }
    }
}
