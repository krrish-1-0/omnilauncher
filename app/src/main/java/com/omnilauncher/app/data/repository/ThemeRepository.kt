package com.omnilauncher.app.data.repository

import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.themeengine.ThemeCatalogEntry
import com.omnilauncher.app.themeengine.ThemeCloudLoader
import com.omnilauncher.app.themeengine.ThemePackConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class ThemeCatalogStats(
    val totalCount: Int = 0,
    val bundledCount: Int = 0,
    val customCount: Int = 0
)

@Singleton
class ThemeRepository @Inject constructor(
    private val themeCloudLoader: ThemeCloudLoader,
    private val launcherPreferences: LauncherPreferences
) {
    private val _allThemes = MutableStateFlow<List<ThemePackConfig>>(emptyList())
    val allThemes: StateFlow<List<ThemePackConfig>> = _allThemes.asStateFlow()

    fun getCatalogStats(): ThemeCatalogStats {
        val list = _allThemes.value
        val custom = list.count { it.isCustom || it.themeId.startsWith("custom_") }
        return ThemeCatalogStats(
            totalCount = list.size,
            bundledCount = (list.size - custom).coerceAtLeast(0),
            customCount = custom
        )
    }

    fun observeActiveTheme(): Flow<ThemePackConfig> = launcherPreferences.settings.map { settings ->
        themeCloudLoader.loadThemeById(settings.activeThemeId)
    }

    suspend fun refreshThemes(): List<ThemePackConfig> {
        val loaded = themeCloudLoader.loadAllAvailableThemes()
        _allThemes.value = loaded
        return loaded
    }

    fun observeFavoriteThemeIds(): Flow<Set<String>> =
        launcherPreferences.settings.map { it.favoriteThemeIds.toSet() }

    suspend fun toggleFavoriteThemeId(themeId: String) {
        launcherPreferences.toggleFavoriteThemeId(themeId)
    }

    suspend fun migrateLegacyFavoritesIfNeeded() {
        launcherPreferences.migrateLegacyFavoritesIfNeeded()
    }

    suspend fun applyTheme(themeId: String) {
        launcherPreferences.setActiveThemeId(themeId)
    }

    suspend fun saveCustomTheme(config: ThemePackConfig): ThemePackConfig {
        val saved = themeCloudLoader.saveCustomTheme(config)
        refreshThemes()
        return saved
    }

    suspend fun deleteCustomTheme(themeId: String): Boolean {
        val deleted = themeCloudLoader.deleteCustomTheme(themeId)
        refreshThemes()
        val current = launcherPreferences.getSettings().activeThemeId
        if (current == themeId) {
            launcherPreferences.setActiveThemeId(ThemePackConfig.default().themeId)
        }
        return deleted
    }

    suspend fun fetchRemoteCatalog(url: String = ThemeCloudLoader.DEFAULT_CATALOG_URL): List<ThemeCatalogEntry> {
        return themeCloudLoader.fetchRemoteCatalog(url)
    }

    suspend fun downloadThemePack(url: String): Result<ThemePackConfig> {
        val result = themeCloudLoader.downloadAndCacheThemePack(url)
        if (result.isSuccess) refreshThemes()
        return result
    }
}
