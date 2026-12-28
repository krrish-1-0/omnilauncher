package com.omnilauncher.app.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.omnilauncher.app.core.glance.GeocodedCity
import com.omnilauncher.app.core.glance.LiveWeatherSnapshot
import com.omnilauncher.app.core.glance.OpenMeteoWeatherClient
import com.omnilauncher.app.core.glance.WeatherLocation
import com.omnilauncher.app.core.glance.WeatherLocationSource
import com.omnilauncher.app.core.permissions.PermissionSnapshot
import com.omnilauncher.app.core.permissions.PermissionStatusRepository
import com.omnilauncher.app.core.platform.ActionResult
import com.omnilauncher.app.core.system.DeviceControlManager
import com.omnilauncher.app.core.system.TorchState
import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import com.omnilauncher.app.data.local.entity.QuickTaskEntity
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.data.repository.FocusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WeatherUiState {
    data object Unconfigured : WeatherUiState
    data object Loading : WeatherUiState
    data class Live(val snapshot: LiveWeatherSnapshot) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

data class FocusUiState(
    val activeSession: FocusSessionEntity? = null,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val todayFocusMinutes: Int = 0,
    val todayCompletedCount: Int = 0,
    val quickTasks: List<QuickTaskEntity> = emptyList(),
    val torchState: TorchState = TorchState.UNAVAILABLE,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val weatherState: WeatherUiState = WeatherUiState.Unconfigured,
    val citySearchQuery: String = "",
    val citySearchResults: List<GeocodedCity> = emptyList(),
    val citySearching: Boolean = false,
    val citySearchError: String? = null,
    val settings: LauncherSettings = LauncherSettings(),
    val errorBanner: String? = null
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    val deviceControlManager: DeviceControlManager,
    private val permissionStatusRepository: PermissionStatusRepository,
    private val launcherPreferences: LauncherPreferences
) : ViewModel() {

    private val tickerMs = MutableStateFlow(System.currentTimeMillis())
    private val weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Unconfigured)
    private val citySearchQuery = MutableStateFlow("")
    private val citySearchResults = MutableStateFlow<List<GeocodedCity>>(emptyList())
    private val citySearching = MutableStateFlow(false)
    private val citySearchError = MutableStateFlow<String?>(null)
    private val errorBanner = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        focusRepository.observeActiveSession(),
        focusRepository.observeTodaySessions(),
        focusRepository.observeQuickTasks(),
        deviceControlManager.torchState,
        permissionStatusRepository.status
    ) { active, todaySessions, tasks, torch, perms ->
        BaseFocusData(active, todaySessions, tasks, torch, perms)
    }

    private val cityFlow = combine(
        citySearchQuery,
        citySearchResults,
        citySearching,
        citySearchError,
        errorBanner
    ) { q, results, searching, err, banner ->
        CitySearchState(q, results, searching, err, banner)
    }

    val uiState: StateFlow<FocusUiState> = combine(
        baseDataFlow,
        launcherPreferences.settings,
        weatherState,
        cityFlow,
        tickerMs
    ) { base, settings, weather, city, now ->
        val active = base.active
        val remaining = if (active != null) {
            FocusRepository.computeRemainingSeconds(active, now)
        } else {
            settings.focusDefaultMinutes * 60
        }
        val completedSessions = base.todaySessions.filter { it.status == FocusSessionEntity.STATUS_COMPLETED }
        val totalMinutes = FocusRepository.computeTotalFocusMinutes(base.todaySessions)

        FocusUiState(
            activeSession = active,
            remainingSeconds = remaining,
            isRunning = active?.status == FocusSessionEntity.STATUS_RUNNING,
            isPaused = active?.status == FocusSessionEntity.STATUS_PAUSED,
            todayFocusMinutes = totalMinutes,
            todayCompletedCount = completedSessions.size,
            quickTasks = base.tasks,
            torchState = base.torch,
            permissions = base.perms,
            weatherState = weather,
            citySearchQuery = city.query,
            citySearchResults = city.results,
            citySearching = city.searching,
            citySearchError = city.error,
            settings = settings,
            errorBanner = city.errorBanner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), FocusUiState())

    init {
        // Battery-friendly reactive ticker: only ticks while a Focus session is actively running.
        viewModelScope.launch {
            focusRepository.observeActiveSession().collectLatest { active ->
                tickerMs.value = System.currentTimeMillis()
                if (active != null && active.status == FocusSessionEntity.STATUS_RUNNING) {
                    while (true) {
                        val now = System.currentTimeMillis()
                        tickerMs.value = now
                        if (FocusRepository.computeRemainingSeconds(active, now) <= 0) {
                            focusRepository.completeActiveSession(now)
                            break
                        }
                        delay(1_000L)
                    }
                }
            }
        }

        // Observe configured weather location and fetch only when explicitly set.
        viewModelScope.launch {
            launcherPreferences.settings
                .map { Triple(it.weatherLocationName, it.weatherLatitude, it.weatherLongitude) to it.weatherLocationSource }
                .distinctUntilChanged()
                .collect { (coords, source) ->
                    val (name, lat, lon) = coords
                    if (source == "NONE" || name.isBlank() || lat == null || lon == null) {
                        weatherState.value = WeatherUiState.Unconfigured
                    } else {
                        refreshWeather(forceRefresh = false)
                    }
                }
        }
    }

    fun refreshPermissions() {
        permissionStatusRepository.refresh()
    }

    fun selectDefaultDuration(durationMinutes: Int) {
        val clamped = durationMinutes.coerceIn(1, 180)
        viewModelScope.launch {
            launcherPreferences.updateSettings { it.copy(focusDefaultMinutes = clamped) }
        }
    }

    fun startFocusSession(durationMinutes: Int = uiState.value.settings.focusDefaultMinutes) {
        viewModelScope.launch {
            focusRepository.startSession(durationMinutes)
            tickerMs.value = System.currentTimeMillis()
        }
    }

    fun pauseFocusSession() {
        viewModelScope.launch {
            focusRepository.pauseActiveSession()
            tickerMs.value = System.currentTimeMillis()
        }
    }

    fun resumeFocusSession() {
        viewModelScope.launch {
            focusRepository.resumeActiveSession()
            tickerMs.value = System.currentTimeMillis()
        }
    }

    fun completeFocusSession() {
        viewModelScope.launch {
            focusRepository.completeActiveSession()
            tickerMs.value = System.currentTimeMillis()
        }
    }

    fun resetFocusSession() {
        viewModelScope.launch {
            focusRepository.resetActiveSession()
            tickerMs.value = System.currentTimeMillis()
        }
    }

    fun addQuickTask(title: String) {
        viewModelScope.launch { focusRepository.addTask(title) }
    }

    fun toggleQuickTask(task: QuickTaskEntity) {
        viewModelScope.launch { focusRepository.toggleTask(task) }
    }

    fun deleteQuickTask(taskId: String) {
        viewModelScope.launch { focusRepository.deleteTask(taskId) }
    }

    fun restoreQuickTask(task: QuickTaskEntity) {
        viewModelScope.launch { focusRepository.restoreTask(task) }
    }

    fun toggleFlashlight() {
        when (val res = deviceControlManager.toggleFlashlightResult()) {
            is ActionResult.Success -> errorBanner.value = null
            is ActionResult.UnsupportedDevice -> errorBanner.value = res.reason
            is ActionResult.Unavailable -> errorBanner.value = res.reason
            is ActionResult.Failed -> errorBanner.value = res.reason
            else -> Unit
        }
    }

    fun dismissError() {
        errorBanner.value = null
    }

    fun refreshWeather(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            val s = launcherPreferences.getSettings()
            val lat = s.weatherLatitude
            val lon = s.weatherLongitude
            if (s.weatherLocationSource == "NONE" || s.weatherLocationName.isBlank() || lat == null || lon == null) {
                weatherState.value = WeatherUiState.Unconfigured
                return@launch
            }
            weatherState.value = WeatherUiState.Loading
            val loc = WeatherLocation(
                name = s.weatherLocationName,
                latitude = lat,
                longitude = lon,
                source = if (s.weatherLocationSource == "GPS") WeatherLocationSource.GPS else WeatherLocationSource.MANUAL
            )
            when (val res = OpenMeteoWeatherClient.fetchCurrentWeather(loc, forceRefresh = forceRefresh)) {
                is ActionResult.Success -> weatherState.value = WeatherUiState.Live(res.value)
                is ActionResult.Unavailable -> weatherState.value = WeatherUiState.Unconfigured
                is ActionResult.Failed -> weatherState.value = WeatherUiState.Error(res.reason)
                else -> weatherState.value = WeatherUiState.Error("Weather unavailable.")
            }
        }
    }

    fun onCityQueryChange(query: String) {
        citySearchQuery.value = query
        citySearchError.value = null
    }

    fun searchCities() {
        val q = citySearchQuery.value.trim()
        if (q.length < 2) {
            citySearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            citySearching.value = true
            citySearchError.value = null
            when (val res = OpenMeteoWeatherClient.searchCities(q)) {
                is ActionResult.Success -> citySearchResults.value = res.value
                is ActionResult.Failed -> citySearchError.value = res.reason
                else -> citySearchError.value = "Unable to search cities."
            }
            citySearching.value = false
        }
    }

    fun selectWeatherCity(city: GeocodedCity) {
        viewModelScope.launch {
            launcherPreferences.setWeatherLocation(
                name = city.displayLabel,
                latitude = city.latitude,
                longitude = city.longitude,
                source = "MANUAL"
            )
            citySearchQuery.value = ""
            citySearchResults.value = emptyList()
            refreshWeather(forceRefresh = true)
        }
    }

    fun clearWeatherLocation() {
        viewModelScope.launch {
            launcherPreferences.setWeatherLocation("", null, null, "NONE")
            OpenMeteoWeatherClient.clearCache()
            weatherState.value = WeatherUiState.Unconfigured
        }
    }

    private data class BaseFocusData(
        val active: FocusSessionEntity?,
        val todaySessions: List<FocusSessionEntity>,
        val tasks: List<QuickTaskEntity>,
        val torch: TorchState,
        val perms: PermissionSnapshot
    )

    private data class CitySearchState(
        val query: String,
        val results: List<GeocodedCity>,
        val searching: Boolean,
        val error: String?,
        val errorBanner: String?
    )
}
