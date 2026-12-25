package com.omnilauncher.app.ui.drawer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.omnilauncher.app.core.ai.AiAppPrediction
import com.omnilauncher.app.core.ai.OfflineHabitPredictorAI
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.LauncherAppsManager
import com.omnilauncher.app.core.permissions.PermissionStatusRepository
import com.omnilauncher.app.core.search.ContactsSearchProvider
import com.omnilauncher.app.core.search.SearchResult
import com.omnilauncher.app.core.search.UniversalSearchEngine
import com.omnilauncher.app.core.system.DeviceControlManager
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.data.repository.AppRepository
import com.omnilauncher.app.data.repository.HomeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

object DrawerMode {
    const val CATEGORIZED = "CATEGORIZED"
    const val VERTICAL_GRID = "VERTICAL_GRID"
    const val HORIZONTAL_PAGED = "HORIZONTAL_PAGED"
    const val MINIMAL_LIST = "MINIMAL_LIST"
    val ALL = listOf(CATEGORIZED, VERTICAL_GRID, HORIZONTAL_PAGED, MINIMAL_LIST)

    fun label(mode: String) = when (mode) {
        CATEGORIZED -> "Smart Categories"
        VERTICAL_GRID -> "Grid"
        HORIZONTAL_PAGED -> "Paged"
        MINIMAL_LIST -> "A–Z List"
        else -> "Smart Categories"
    }
}

data class DrawerUiState(
    val searchQuery: String = "",
    val drawerMode: String = DrawerMode.CATEGORIZED,
    val allApps: List<AppInfo> = emptyList(),
    val categorizedApps: Map<AppCategory, List<AppInfo>> = emptyMap(),
    val suggestedApps: List<AiAppPrediction> = emptyList(),
    val searchResults: List<SearchResult> = emptyList(),
    val contactsPermissionGranted: Boolean = false,
    val settings: LauncherSettings = LauncherSettings()
)

@OptIn(FlowPreview::class)
@HiltViewModel
class DrawerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appRepository: AppRepository,
    private val homeRepository: HomeRepository,
    private val searchEngine: UniversalSearchEngine,
    private val launcherAppsManager: LauncherAppsManager,
    private val contactsSearchProvider: ContactsSearchProvider,
    private val deviceControlManager: DeviceControlManager,
    private val offlineHabitPredictorAI: OfflineHabitPredictorAI,
    private val permissionStatusRepository: PermissionStatusRepository,
    val iconCache: IconCache
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _predictionTick = MutableStateFlow(0L)

    private val _searchResults: StateFlow<List<SearchResult>> = combine(
        _searchQuery.debounce(150L).distinctUntilChanged(),
        appRepository.observeVisibleApps(),
        permissionStatusRepository.status
    ) { q, apps, _ -> q to apps }
        .flatMapLatest { (q, apps) ->
            flow {
                emit(if (q.isBlank()) emptyList() else searchEngine.search(q, apps))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val metaFlow = combine(
        permissionStatusRepository.status,
        _predictionTick
    ) { perms, tick -> perms to tick }

    val uiState: StateFlow<DrawerUiState> = combine(
        _searchQuery,
        appRepository.observeVisibleApps(),
        appRepository.settings,
        _searchResults,
        metaFlow
    ) { query, apps, settings, results, (perms, _) ->
        // Only surface suggestions backed by real launch history (confidence > 0.05)
        val predictions = offlineHabitPredictorAI
            .predictTopApps(apps, limit = 5)
            .filter { it.score > 0.05f }

        DrawerUiState(
            searchQuery = query,
            drawerMode = settings.drawerMode,
            allApps = apps,
            categorizedApps = apps.groupBy { it.category }.toSortedMap(compareBy { it.ordinal }),
            suggestedApps = predictions,
            searchResults = results,
            contactsPermissionGranted = perms.contactsGranted,
            settings = settings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DrawerUiState())

    init {
        viewModelScope.launch {
            offlineHabitPredictorAI.importJson(homeRepository.getHabitAiJson())
            _predictionTick.value = System.currentTimeMillis()
        }
    }

    fun onQueryChange(q: String) { _searchQuery.value = q }
    fun clearSearch() { _searchQuery.value = "" }
    fun refreshPermissions() { permissionStatusRepository.refresh() }
    fun setDrawerMode(mode: String) { viewModelScope.launch { appRepository.updateDrawerMode(mode) } }
    fun recategorize(app: AppInfo, category: AppCategory) { viewModelScope.launch { appRepository.updateAppCategory(app, category) } }

    fun launchApp(app: AppInfo) {
        offlineHabitPredictorAI.recordLaunch(app.appKey)
        _predictionTick.value = System.currentTimeMillis()
        viewModelScope.launch {
            homeRepository.saveHabitAiJson(offlineHabitPredictorAI.exportJson())
        }
        appRepository.launchApp(app)
    }

    fun launchShortcut(result: SearchResult.Shortcut) { launcherAppsManager.launchShortcut(result.shortcut) }

    fun dialContact(phoneNumber: String) { contactsSearchProvider.dialContact(phoneNumber) }
    fun smsContact(phoneNumber: String) { contactsSearchProvider.smsContact(phoneNumber) }
    fun whatsappContact(phoneNumber: String) { contactsSearchProvider.whatsappContact(phoneNumber) }

    fun executeSystemAction(actionId: String) {
        when (actionId) {
            "FLASHLIGHT" -> deviceControlManager.toggleFlashlightResult()
            "WIFI" -> deviceControlManager.openInternetPanel()
            "BLUETOOTH" -> deviceControlManager.openBluetoothSettings()
            "BATTERY" -> deviceControlManager.openBatterySettings()
            "DISPLAY" -> deviceControlManager.openDisplaySettings()
            "VOLUME" -> deviceControlManager.openVolumePanel()
        }
    }

    fun openWebSearch(query: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
