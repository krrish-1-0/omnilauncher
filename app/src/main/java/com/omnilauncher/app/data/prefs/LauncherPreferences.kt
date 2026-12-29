package com.omnilauncher.app.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.omnilauncher.app.core.layout.HomeGridPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.launcherSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "omni_launcher_settings"
)

@Serializable
@Immutable
data class LauncherSettings(
    val activeThemeId: String = "travertine_terraces",
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val iconSizeScale: Float = 1.0f,
    val iconShape: String = "SQUIRCLE",
    val blurIntensity: Float = 0.65f,
    val monochromeIcons: Boolean = true,
    val hideIconLabels: Boolean = false,
    val dynamicMaterialYou: Boolean = false,
    val drawerMode: String = "CATEGORIZED",
    val focusModeEnabled: Boolean = false,
    val edgeWheelSide: String = "RIGHT", // OFF, LEFT, RIGHT
    val swipeDownAction: String = "SEARCH", // SEARCH, CONTROLS, FLASHLIGHT, NONE
    val doubleTapLockEnabled: Boolean = false,
    val dockIconCount: Int = 4,
    val dockStyleOverride: String = "THEME_DEFAULT",
    val clockStyleOverride: String = "THEME_DEFAULT",
    val pageTransition: String = "DEPTH",
    val iconCornerRadiusDp: Int = 16,
    val fontScale: Float = 1.0f,
    val wallpaperDimAlpha: Float = 0.22f,
    val showHelpDots: Boolean = false,
    val hasCompletedTour: Boolean = false,
    val animationSpeedMultiplier: Float = 1.0f,
    val quickTasksJson: String = "[]",
    val habitAiJson: String = "",
    val liveWallpaperBgEnabled: Boolean = true,
    val activeIconPackId: String = "BUILTIN_OMNI_MINERAL",
    val iconPaddingScale: Float = 0.86f,
    val gyroParallaxEnabled: Boolean = true,
    val performanceMode: String = "BALANCED", // ECO (Battery saver), BALANCED, HIGH_REFRESH (High motion)
    val contextMode: String = "PERSONAL",     // Reserved for P2 Contexts; hidden in v6.0 UI
    val homePageCount: Int = 2,
    val homeLayoutMode: String = "CLASSIC",
    val customWallpaperUri: String = "",
    // v5 Redesign: honest weather location, focus preferences, appearance & accessibility
    val weatherLocationName: String = "",
    val weatherLatitude: Double? = null,
    val weatherLongitude: Double? = null,
    val weatherLocationSource: String = "NONE", // NONE, MANUAL, GPS
    val focusDefaultMinutes: Int = 25,
    val focusAutoStartTimer: Boolean = false,
    val dailyWellbeingGoalHours: Int = 4,
    val reducedMotionEnabled: Boolean = false,
    val darkThemeMode: String = "SYSTEM", // DARK, LIGHT, SYSTEM
    // v6 Redesign: unified favorites in settings/backup & optional Focus Hub page
    val favoriteThemeIds: List<String> = emptyList(),
    val showFocusPage: Boolean = true,
    val showHomeAddButton: Boolean = false,
    val pageLayoutModes: Map<Int, String> = emptyMap(),
    val accentColorHex: String = "#A8E6CF",
    val wallpaperAnimationMode: String = "CINEMA_KEN_BURNS"
) {
    fun layoutModeForPage(pageIndex: Int): String {
        val raw = pageLayoutModes[pageIndex] ?: homeLayoutMode
        return LauncherPreferences.normalizeHomePageLayoutMode(raw)
    }
}

@Singleton
class LauncherPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val ICON_SIZE_SCALE = floatPreferencesKey("icon_size_scale")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        val HIDE_ICON_LABELS = booleanPreferencesKey("hide_icon_labels")
        val DYNAMIC_MATERIAL_YOU = booleanPreferencesKey("dynamic_material_you")
        val DRAWER_MODE = stringPreferencesKey("drawer_mode")
        val FOCUS_MODE_ENABLED = booleanPreferencesKey("focus_mode_enabled")
        val EDGE_WHEEL_SIDE = stringPreferencesKey("edge_wheel_side")
        val SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        val DOUBLE_TAP_LOCK_ENABLED = booleanPreferencesKey("double_tap_lock_enabled")
        val DOCK_ICON_COUNT = intPreferencesKey("dock_icon_count")
        val DOCK_STYLE_OVERRIDE = stringPreferencesKey("dock_style_override")
        val CLOCK_STYLE_OVERRIDE = stringPreferencesKey("clock_style_override")
        val PAGE_TRANSITION = stringPreferencesKey("page_transition")
        val ICON_CORNER_RADIUS_DP = intPreferencesKey("icon_corner_radius_dp")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val WALLPAPER_DIM_ALPHA = floatPreferencesKey("wallpaper_dim_alpha")
        val SHOW_HELP_DOTS = booleanPreferencesKey("show_help_dots")
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val ANIMATION_SPEED_MULTIPLIER = floatPreferencesKey("animation_speed_multiplier")
        val QUICK_TASKS_JSON = stringPreferencesKey("quick_tasks_json")
        val HABIT_AI_JSON = stringPreferencesKey("habit_ai_json")
        val LIVE_WALLPAPER_BG_ENABLED = booleanPreferencesKey("live_wallpaper_bg_enabled")
        val ACTIVE_ICON_PACK_ID = stringPreferencesKey("active_icon_pack_id")
        val ICON_PADDING_SCALE = floatPreferencesKey("icon_padding_scale")
        val GYRO_PARALLAX_ENABLED = booleanPreferencesKey("gyro_parallax_enabled")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val CONTEXT_MODE = stringPreferencesKey("context_mode")
        val HOME_PAGE_COUNT = intPreferencesKey("home_page_count")
        val HOME_LAYOUT_MODE = stringPreferencesKey("home_layout_mode")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val WEATHER_LOCATION_NAME = stringPreferencesKey("weather_location_name")
        val WEATHER_LATITUDE = doublePreferencesKey("weather_latitude")
        val WEATHER_LONGITUDE = doublePreferencesKey("weather_longitude")
        val WEATHER_LOCATION_SOURCE = stringPreferencesKey("weather_location_source")
        val FOCUS_DEFAULT_MINUTES = intPreferencesKey("focus_default_minutes")
        val FOCUS_AUTO_START_TIMER = booleanPreferencesKey("focus_auto_start_timer")
        val DAILY_WELLBEING_GOAL_HOURS = intPreferencesKey("daily_wellbeing_goal_hours")
        val REDUCED_MOTION_ENABLED = booleanPreferencesKey("reduced_motion_enabled")
        val DARK_THEME_MODE = stringPreferencesKey("dark_theme_mode")
        val FAVORITE_THEME_IDS = stringSetPreferencesKey("favorite_theme_ids")
        val SHOW_FOCUS_PAGE = booleanPreferencesKey("show_focus_page")
        val SHOW_HOME_ADD_BUTTON = booleanPreferencesKey("show_home_add_button")
        val PAGE_LAYOUT_MODES = stringPreferencesKey("page_layout_modes")
        val LEGACY_FAVORITES_MIGRATED = booleanPreferencesKey("legacy_favorites_migrated")
        val ACCENT_COLOR_HEX = stringPreferencesKey("accent_color_hex")
        val WALLPAPER_ANIMATION_MODE = stringPreferencesKey("wallpaper_animation_mode")
    }

    val settings: Flow<LauncherSettings> = context.launcherSettingsStore.data
        .catch { cause -> if (cause is IOException) emit(emptyPreferences()) else throw cause }
        .map(::mapSettings)

    suspend fun getSettings(): LauncherSettings = settings.first()

    /**
     * Atomically reads the latest settings in DataStore and applies [transform] without
     * risking stale Compose snapshot overwrites.
     */
    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        context.launcherSettingsStore.edit { prefs ->
            val current = mapSettings(prefs)
            writeSettings(prefs, transform(current))
        }
    }

    /**
     * One-time idempotent migration of legacy SharedPreferences theme favorites
     * (`omni_theme_favorites` / `fav_ids`) into DataStore `favoriteThemeIds`.
     */
    suspend fun migrateLegacyFavoritesIfNeeded() {
        context.launcherSettingsStore.edit { prefs ->
            if (prefs[Keys.LEGACY_FAVORITES_MIGRATED] == true) return@edit
            val legacyPrefs = context.applicationContext
                .getSharedPreferences(LEGACY_FAVORITES_PREFS_NAME, Context.MODE_PRIVATE)
            val legacyIds = legacyPrefs.getStringSet(LEGACY_FAVORITES_KEY, emptySet())
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
            val existing = prefs[Keys.FAVORITE_THEME_IDS].orEmpty()
            if (legacyIds.isNotEmpty()) {
                prefs[Keys.FAVORITE_THEME_IDS] = (existing + legacyIds)
                legacyPrefs.edit().remove(LEGACY_FAVORITES_KEY).apply()
            }
            prefs[Keys.LEGACY_FAVORITES_MIGRATED] = true
        }
    }

    suspend fun toggleFavoriteThemeId(themeId: String) {
        if (themeId.isBlank()) return
        updateSettings { current ->
            val updated = if (themeId in current.favoriteThemeIds) {
                current.favoriteThemeIds - themeId
            } else {
                (current.favoriteThemeIds + themeId).distinct().sorted()
            }
            current.copy(favoriteThemeIds = updated)
        }
    }

    suspend fun setShowFocusPage(show: Boolean) = update { it[Keys.SHOW_FOCUS_PAGE] = show }

    suspend fun setShowHomeAddButton(show: Boolean) = update { it[Keys.SHOW_HOME_ADD_BUTTON] = show }

    suspend fun setPageLayoutMode(pageIndex: Int, mode: String) {
        val normalized = normalizeHomePageLayoutMode(mode)
        updateSettings { current ->
            val updated = current.pageLayoutModes.toMutableMap()
            updated[pageIndex.coerceAtLeast(0)] = normalized
            current.copy(pageLayoutModes = updated)
        }
    }

    suspend fun setActiveThemeId(themeId: String) = update { it[Keys.ACTIVE_THEME_ID] = themeId }
    suspend fun setAccentColorHex(hex: String) = update { it[Keys.ACCENT_COLOR_HEX] = hex }
    suspend fun setGridDimensions(columns: Int, rows: Int) = update {
        it[Keys.GRID_COLUMNS] = HomeGridPolicy.clampColumns(columns)
        it[Keys.GRID_ROWS] = HomeGridPolicy.clampRows(rows)
    }
    suspend fun setIconSizeScale(scale: Float) = update { it[Keys.ICON_SIZE_SCALE] = scale.coerceIn(0.6f, 1.3f) }
    suspend fun setIconShape(shape: String) = update { it[Keys.ICON_SHAPE] = shape }
    suspend fun setBlurIntensity(intensity: Float) = update { it[Keys.BLUR_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setMonochromeIcons(enabled: Boolean) = update { it[Keys.MONOCHROME_ICONS] = enabled }
    suspend fun setHideIconLabels(hidden: Boolean) = update { it[Keys.HIDE_ICON_LABELS] = hidden }
    suspend fun setDynamicMaterialYou(enabled: Boolean) = update { it[Keys.DYNAMIC_MATERIAL_YOU] = enabled }
    suspend fun setDrawerMode(mode: String) = update { it[Keys.DRAWER_MODE] = mode }
    suspend fun setFocusModeEnabled(enabled: Boolean) = update { it[Keys.FOCUS_MODE_ENABLED] = enabled }
    suspend fun setEdgeWheelSide(side: String) = update { it[Keys.EDGE_WHEEL_SIDE] = normalizeEdgeWheelSide(side) }
    suspend fun setSwipeDownAction(action: String) = update { it[Keys.SWIPE_DOWN_ACTION] = normalizeSwipeDownAction(action) }
    suspend fun setDoubleTapLockEnabled(enabled: Boolean) = update { it[Keys.DOUBLE_TAP_LOCK_ENABLED] = enabled }
    suspend fun setShowHelpDots(enabled: Boolean) = update { it[Keys.SHOW_HELP_DOTS] = enabled }
    suspend fun setHasCompletedTour(completed: Boolean) = update { it[Keys.HAS_COMPLETED_TOUR] = completed }
    suspend fun setQuickTasksJson(json: String) = update { it[Keys.QUICK_TASKS_JSON] = json }
    suspend fun setHabitAiJson(json: String) = update { it[Keys.HABIT_AI_JSON] = json }
    suspend fun setActiveIconPackId(packId: String) = update { it[Keys.ACTIVE_ICON_PACK_ID] = packId }
    suspend fun setIconPaddingScale(scale: Float) = update { it[Keys.ICON_PADDING_SCALE] = scale.coerceIn(0.65f, 1.15f) }
    suspend fun setHomePageCount(count: Int) = update { it[Keys.HOME_PAGE_COUNT] = HomeGridPolicy.pageCount(count) }
    suspend fun setHomeLayoutMode(mode: String) = update { it[Keys.HOME_LAYOUT_MODE] = mode }
    suspend fun setWeatherLocation(name: String, latitude: Double?, longitude: Double?, source: String) = update {
        it[Keys.WEATHER_LOCATION_NAME] = name
        it[Keys.WEATHER_LOCATION_SOURCE] = source
        if (latitude != null && longitude != null) {
            it[Keys.WEATHER_LATITUDE] = latitude
            it[Keys.WEATHER_LONGITUDE] = longitude
        } else {
            it.remove(Keys.WEATHER_LATITUDE)
            it.remove(Keys.WEATHER_LONGITUDE)
        }
    }

    suspend fun applySettings(newSettings: LauncherSettings) {
        update { prefs -> writeSettings(prefs, newSettings) }
    }

    suspend fun resetToDefaults() = applySettings(LauncherSettings(hasCompletedTour = true))

    private suspend fun update(block: (MutablePreferences) -> Unit) {
        context.launcherSettingsStore.edit(block)
    }

    private fun writeSettings(prefs: MutablePreferences, newSettings: LauncherSettings) {
        prefs[Keys.ACTIVE_THEME_ID] = newSettings.activeThemeId
        prefs[Keys.GRID_COLUMNS] = HomeGridPolicy.clampColumns(newSettings.gridColumns)
        prefs[Keys.GRID_ROWS] = HomeGridPolicy.clampRows(newSettings.gridRows)
        prefs[Keys.ICON_SIZE_SCALE] = newSettings.iconSizeScale.coerceIn(0.6f, 1.3f)
        prefs[Keys.ICON_SHAPE] = newSettings.iconShape
        prefs[Keys.BLUR_INTENSITY] = newSettings.blurIntensity.coerceIn(0f, 1f)
        prefs[Keys.MONOCHROME_ICONS] = newSettings.monochromeIcons
        prefs[Keys.HIDE_ICON_LABELS] = newSettings.hideIconLabels
        prefs[Keys.DYNAMIC_MATERIAL_YOU] = newSettings.dynamicMaterialYou
        prefs[Keys.DRAWER_MODE] = newSettings.drawerMode
        prefs[Keys.FOCUS_MODE_ENABLED] = newSettings.focusModeEnabled
        prefs[Keys.EDGE_WHEEL_SIDE] = normalizeEdgeWheelSide(newSettings.edgeWheelSide)
        prefs[Keys.SWIPE_DOWN_ACTION] = normalizeSwipeDownAction(newSettings.swipeDownAction)
        prefs[Keys.DOUBLE_TAP_LOCK_ENABLED] = newSettings.doubleTapLockEnabled
        prefs[Keys.DOCK_ICON_COUNT] = HomeGridPolicy.clampDockSlots(newSettings.dockIconCount)
        prefs[Keys.DOCK_STYLE_OVERRIDE] = newSettings.dockStyleOverride
        prefs[Keys.CLOCK_STYLE_OVERRIDE] = newSettings.clockStyleOverride
        prefs[Keys.PAGE_TRANSITION] = newSettings.pageTransition
        prefs[Keys.ICON_CORNER_RADIUS_DP] = newSettings.iconCornerRadiusDp.coerceIn(0, 32)
        prefs[Keys.FONT_SCALE] = newSettings.fontScale.coerceIn(0.85f, 1.25f)
        prefs[Keys.WALLPAPER_DIM_ALPHA] = newSettings.wallpaperDimAlpha.coerceIn(0f, 0.85f)
        prefs[Keys.SHOW_HELP_DOTS] = newSettings.showHelpDots
        prefs[Keys.HAS_COMPLETED_TOUR] = newSettings.hasCompletedTour
        prefs[Keys.ANIMATION_SPEED_MULTIPLIER] = newSettings.animationSpeedMultiplier.coerceIn(0.4f, 2.0f)
        prefs[Keys.QUICK_TASKS_JSON] = newSettings.quickTasksJson
        prefs[Keys.HABIT_AI_JSON] = newSettings.habitAiJson
        prefs[Keys.LIVE_WALLPAPER_BG_ENABLED] = newSettings.liveWallpaperBgEnabled
        prefs[Keys.ACTIVE_ICON_PACK_ID] = newSettings.activeIconPackId
        prefs[Keys.ICON_PADDING_SCALE] = newSettings.iconPaddingScale.coerceIn(0.65f, 1.15f)
        prefs[Keys.GYRO_PARALLAX_ENABLED] = newSettings.gyroParallaxEnabled
        prefs[Keys.PERFORMANCE_MODE] = normalizePerformanceMode(newSettings.performanceMode)
        prefs[Keys.CONTEXT_MODE] = newSettings.contextMode
        prefs[Keys.HOME_PAGE_COUNT] = HomeGridPolicy.pageCount(newSettings.homePageCount)
        prefs[Keys.HOME_LAYOUT_MODE] = newSettings.homeLayoutMode
        prefs[Keys.CUSTOM_WALLPAPER_URI] = newSettings.customWallpaperUri
        prefs[Keys.WEATHER_LOCATION_NAME] = newSettings.weatherLocationName
        prefs[Keys.WEATHER_LOCATION_SOURCE] = newSettings.weatherLocationSource
        if (newSettings.weatherLatitude != null && newSettings.weatherLongitude != null) {
            prefs[Keys.WEATHER_LATITUDE] = newSettings.weatherLatitude
            prefs[Keys.WEATHER_LONGITUDE] = newSettings.weatherLongitude
        } else {
            prefs.remove(Keys.WEATHER_LATITUDE)
            prefs.remove(Keys.WEATHER_LONGITUDE)
        }
        prefs[Keys.FOCUS_DEFAULT_MINUTES] = newSettings.focusDefaultMinutes.coerceIn(5, 180)
        prefs[Keys.FOCUS_AUTO_START_TIMER] = newSettings.focusAutoStartTimer
        prefs[Keys.DAILY_WELLBEING_GOAL_HOURS] = newSettings.dailyWellbeingGoalHours.coerceIn(1, 16)
        prefs[Keys.REDUCED_MOTION_ENABLED] = newSettings.reducedMotionEnabled
        prefs[Keys.DARK_THEME_MODE] = normalizeDarkThemeMode(newSettings.darkThemeMode)
        prefs[Keys.FAVORITE_THEME_IDS] = newSettings.favoriteThemeIds.filter { it.isNotBlank() }.toSet()
        prefs[Keys.SHOW_FOCUS_PAGE] = newSettings.showFocusPage
        prefs[Keys.SHOW_HOME_ADD_BUTTON] = newSettings.showHomeAddButton
        prefs[Keys.PAGE_LAYOUT_MODES] = encodePageLayoutModes(newSettings.pageLayoutModes)
        prefs[Keys.ACCENT_COLOR_HEX] = newSettings.accentColorHex
        prefs[Keys.WALLPAPER_ANIMATION_MODE] = normalizeWallpaperAnimationMode(newSettings.wallpaperAnimationMode)
    }

    private fun mapSettings(prefs: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: d.activeThemeId,
            gridColumns = HomeGridPolicy.clampColumns(prefs[Keys.GRID_COLUMNS] ?: d.gridColumns),
            gridRows = HomeGridPolicy.clampRows(prefs[Keys.GRID_ROWS] ?: d.gridRows),
            iconSizeScale = (prefs[Keys.ICON_SIZE_SCALE] ?: d.iconSizeScale).coerceIn(0.6f, 1.3f),
            iconShape = prefs[Keys.ICON_SHAPE] ?: d.iconShape,
            blurIntensity = (prefs[Keys.BLUR_INTENSITY] ?: d.blurIntensity).coerceIn(0f, 1f),
            monochromeIcons = prefs[Keys.MONOCHROME_ICONS] ?: d.monochromeIcons,
            hideIconLabels = prefs[Keys.HIDE_ICON_LABELS] ?: d.hideIconLabels,
            dynamicMaterialYou = prefs[Keys.DYNAMIC_MATERIAL_YOU] ?: d.dynamicMaterialYou,
            drawerMode = prefs[Keys.DRAWER_MODE] ?: d.drawerMode,
            focusModeEnabled = prefs[Keys.FOCUS_MODE_ENABLED] ?: d.focusModeEnabled,
            edgeWheelSide = normalizeEdgeWheelSide(prefs[Keys.EDGE_WHEEL_SIDE] ?: d.edgeWheelSide),
            swipeDownAction = normalizeSwipeDownAction(prefs[Keys.SWIPE_DOWN_ACTION] ?: d.swipeDownAction),
            doubleTapLockEnabled = prefs[Keys.DOUBLE_TAP_LOCK_ENABLED] ?: d.doubleTapLockEnabled,
            dockIconCount = HomeGridPolicy.clampDockSlots(prefs[Keys.DOCK_ICON_COUNT] ?: d.dockIconCount),
            dockStyleOverride = prefs[Keys.DOCK_STYLE_OVERRIDE] ?: d.dockStyleOverride,
            clockStyleOverride = prefs[Keys.CLOCK_STYLE_OVERRIDE] ?: d.clockStyleOverride,
            pageTransition = prefs[Keys.PAGE_TRANSITION] ?: d.pageTransition,
            iconCornerRadiusDp = (prefs[Keys.ICON_CORNER_RADIUS_DP] ?: d.iconCornerRadiusDp).coerceIn(0, 32),
            fontScale = (prefs[Keys.FONT_SCALE] ?: d.fontScale).coerceIn(0.85f, 1.25f),
            wallpaperDimAlpha = (prefs[Keys.WALLPAPER_DIM_ALPHA] ?: d.wallpaperDimAlpha).coerceIn(0f, 0.85f),
            showHelpDots = prefs[Keys.SHOW_HELP_DOTS] ?: d.showHelpDots,
            hasCompletedTour = prefs[Keys.HAS_COMPLETED_TOUR] ?: d.hasCompletedTour,
            animationSpeedMultiplier = (prefs[Keys.ANIMATION_SPEED_MULTIPLIER] ?: d.animationSpeedMultiplier).coerceIn(0.4f, 2.0f),
            quickTasksJson = prefs[Keys.QUICK_TASKS_JSON] ?: d.quickTasksJson,
            habitAiJson = prefs[Keys.HABIT_AI_JSON] ?: d.habitAiJson,
            liveWallpaperBgEnabled = prefs[Keys.LIVE_WALLPAPER_BG_ENABLED] ?: d.liveWallpaperBgEnabled,
            activeIconPackId = prefs[Keys.ACTIVE_ICON_PACK_ID] ?: d.activeIconPackId,
            iconPaddingScale = (prefs[Keys.ICON_PADDING_SCALE] ?: d.iconPaddingScale).coerceIn(0.65f, 1.15f),
            gyroParallaxEnabled = prefs[Keys.GYRO_PARALLAX_ENABLED] ?: d.gyroParallaxEnabled,
            performanceMode = normalizePerformanceMode(prefs[Keys.PERFORMANCE_MODE] ?: d.performanceMode),
            contextMode = prefs[Keys.CONTEXT_MODE] ?: d.contextMode,
            homePageCount = HomeGridPolicy.pageCount(prefs[Keys.HOME_PAGE_COUNT] ?: d.homePageCount),
            homeLayoutMode = prefs[Keys.HOME_LAYOUT_MODE] ?: d.homeLayoutMode,
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI] ?: d.customWallpaperUri,
            weatherLocationName = prefs[Keys.WEATHER_LOCATION_NAME] ?: d.weatherLocationName,
            weatherLatitude = prefs[Keys.WEATHER_LATITUDE],
            weatherLongitude = prefs[Keys.WEATHER_LONGITUDE],
            weatherLocationSource = prefs[Keys.WEATHER_LOCATION_SOURCE] ?: d.weatherLocationSource,
            focusDefaultMinutes = (prefs[Keys.FOCUS_DEFAULT_MINUTES] ?: d.focusDefaultMinutes).coerceIn(5, 180),
            focusAutoStartTimer = prefs[Keys.FOCUS_AUTO_START_TIMER] ?: d.focusAutoStartTimer,
            dailyWellbeingGoalHours = (prefs[Keys.DAILY_WELLBEING_GOAL_HOURS] ?: d.dailyWellbeingGoalHours).coerceIn(1, 16),
            reducedMotionEnabled = prefs[Keys.REDUCED_MOTION_ENABLED] ?: d.reducedMotionEnabled,
            darkThemeMode = normalizeDarkThemeMode(prefs[Keys.DARK_THEME_MODE] ?: d.darkThemeMode),
            favoriteThemeIds = prefs[Keys.FAVORITE_THEME_IDS]?.sorted() ?: d.favoriteThemeIds,
            showFocusPage = prefs[Keys.SHOW_FOCUS_PAGE] ?: d.showFocusPage,
            showHomeAddButton = prefs[Keys.SHOW_HOME_ADD_BUTTON] ?: d.showHomeAddButton,
            pageLayoutModes = decodePageLayoutModes(prefs[Keys.PAGE_LAYOUT_MODES]),
            accentColorHex = prefs[Keys.ACCENT_COLOR_HEX] ?: d.accentColorHex,
            wallpaperAnimationMode = normalizeWallpaperAnimationMode(prefs[Keys.WALLPAPER_ANIMATION_MODE] ?: d.wallpaperAnimationMode)
        )
    }

    companion object {
        const val LEGACY_FAVORITES_PREFS_NAME = "omni_theme_favorites"
        const val LEGACY_FAVORITES_KEY = "fav_ids"

        fun normalizePerformanceMode(raw: String): String = when (raw.uppercase()) {
            "ECO", "ECO_30HZ", "BATTERY_SAVER" -> "ECO"
            "HIGH_REFRESH", "PRO_120HZ", "HIGH_MOTION" -> "HIGH_REFRESH"
            else -> "BALANCED"
        }

        const val PAGE_MODE_CLASSIC = "CLASSIC"
        const val PAGE_MODE_ALL_APPS = "ALL_APPS"
        const val PAGE_MODE_FOLDERS = "FOLDERS"
        const val PAGE_MODE_SMART_CATEGORIES = "SMART_CATEGORIES"
        const val PAGE_MODE_PHONE_CATEGORIES = "PHONE_CATEGORIES"

        fun normalizeHomePageLayoutMode(raw: String?): String = when (raw?.trim()?.uppercase()) {
            "ALL_APPS", "ALL_APPS_NO_FOLDERS" -> PAGE_MODE_ALL_APPS
            "FOLDERS", "FOLDERS_ONLY" -> PAGE_MODE_FOLDERS
            "SMART_CATEGORIES", "SYSTEM_CATEGORIES", "CATEGORIES" -> PAGE_MODE_SMART_CATEGORIES
            "PHONE_CATEGORIES", "PHONE_DEFAULT_CATEGORIES", "ANDROID_CATEGORIES" -> PAGE_MODE_PHONE_CATEGORIES
            else -> PAGE_MODE_CLASSIC
        }

        fun homePageLayoutModeLabel(mode: String?): String = when (normalizeHomePageLayoutMode(mode)) {
            PAGE_MODE_ALL_APPS -> "All Apps"
            PAGE_MODE_FOLDERS -> "Folders"
            PAGE_MODE_SMART_CATEGORIES -> "Smart Categories"
            PAGE_MODE_PHONE_CATEGORIES -> "Phone Categories"
            else -> "Custom Grid"
        }

        fun encodePageLayoutModes(map: Map<Int, String>): String =
            map.entries
                .sortedBy { it.key }
                .joinToString(",") { (k, v) -> "$k:${normalizeHomePageLayoutMode(v)}" }

        fun decodePageLayoutModes(raw: String?): Map<Int, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.split(",")
                .mapNotNull { token ->
                    val parts = token.split(":")
                    if (parts.size != 2) return@mapNotNull null
                    val idx = parts[0].trim().toIntOrNull() ?: return@mapNotNull null
                    idx to normalizeHomePageLayoutMode(parts[1])
                }
                .toMap()
        }

        fun normalizeWallpaperAnimationMode(raw: String?): String = when (raw?.trim()?.uppercase()) {
            "OFF", "NONE", "STATIC" -> "OFF"
            "COSMIC_STARDUST", "STARDUST" -> "COSMIC_STARDUST"
            "FLOATING_EMBERS", "EMBERS" -> "FLOATING_EMBERS"
            "AURORA_BREATH", "AURORA" -> "AURORA_BREATH"
            "SUBTLE_PULSE", "BREATH", "PULSE" -> "SUBTLE_PULSE"
            else -> "CINEMA_KEN_BURNS"
        }

        fun wallpaperAnimationLabel(mode: String?): String = when (normalizeWallpaperAnimationMode(mode)) {
            "OFF" -> "Static"
            "COSMIC_STARDUST" -> "Stardust"
            "FLOATING_EMBERS" -> "Embers"
            "AURORA_BREATH" -> "Aurora"
            "SUBTLE_PULSE" -> "Breath"
            else -> "Cinema Pan"
        }

        fun performanceModeLabel(mode: String): String = when (normalizePerformanceMode(mode)) {
            "ECO" -> "Battery saver"
            "HIGH_REFRESH" -> "High motion"
            else -> "Balanced"
        }

        fun normalizeDarkThemeMode(raw: String): String = when (raw.uppercase()) {
            "LIGHT" -> "LIGHT"
            "SYSTEM" -> "SYSTEM"
            else -> "DARK"
        }

        fun normalizeEdgeWheelSide(raw: String): String = when (raw.uppercase()) {
            "LEFT" -> "LEFT"
            "OFF" -> "OFF"
            else -> "RIGHT"
        }

        fun normalizeSwipeDownAction(raw: String): String = when (raw.uppercase()) {
            "SEARCH" -> "SEARCH"
            "CONTROLS" -> "CONTROLS"
            "FLASHLIGHT" -> "FLASHLIGHT"
            "NONE" -> "NONE"
            // Legacy NOTIFICATIONS used unsupported private reflection; map safely to SEARCH.
            else -> "SEARCH"
        }
    }
}
