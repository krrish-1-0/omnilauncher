package com.omnilauncher.app.data.repository

import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.LauncherAppsManager
import com.omnilauncher.app.core.notifications.OmniNotificationListener
import com.omnilauncher.app.data.local.dao.AppOverrideDao
import com.omnilauncher.app.data.local.entity.AppOverrideEntity
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppRepository @Inject constructor(
    private val launcherAppsManager: LauncherAppsManager,
    private val iconCache: IconCache,
    private val appOverrideDao: AppOverrideDao,
    private val launcherPreferences: LauncherPreferences
) {
    val settings: Flow<LauncherSettings> = launcherPreferences.settings

    fun observeAllApps(): Flow<List<AppInfo>> = combine(
        launcherAppsManager.installedApps,
        appOverrideDao.observeAll(),
        OmniNotificationListener.unreadCounts
    ) { installed, overrides, unreadMap ->
        val overrideMap = overrides.associateBy { it.appKey }
        installed.map { raw ->
            val ov = overrideMap[raw.appKey]
            AppInfo(
                packageName = raw.packageName,
                activityName = raw.activityName,
                defaultLabel = raw.label,
                customLabel = ov?.customLabel,
                category = AppCategory.fromNameOrNull(ov?.categoryOverride) ?: raw.category,
                phoneCategory = raw.phoneCategory,
                userHandle = raw.userHandle,
                isHidden = ov?.isHidden ?: false,
                isLocked = ov?.isLocked ?: false,
                isDistracting = ov?.isDistracting ?: false,
                customIconPath = ov?.customIconPath,
                iconPackPkg = ov?.iconPackPkg,
                iconPackDrawable = ov?.iconPackDrawable,
                shapeOverride = ov?.shapeOverride,
                scaleOverride = ov?.scaleOverride,
                swipeUpActionJson = ov?.swipeUpActionJson,
                unreadCount = unreadMap[raw.packageName] ?: 0,
                userSerialNumber = raw.userSerialNumber,
                isPrimaryProfile = raw.isPrimaryProfile
            )
        }.sortedBy { it.displayLabel.lowercase() }
    }

    fun observeVisibleApps(): Flow<List<AppInfo>> = observeAllApps().map { apps ->
        apps.filterNot { it.isHidden }
    }

    fun observeHiddenApps(): Flow<List<AppInfo>> = observeAllApps().map { apps ->
        apps.filter { it.isHidden }
    }

    suspend fun saveOverride(override: AppOverrideEntity) {
        appOverrideDao.upsert(override)
    }

    suspend fun resetOverride(appKey: String) {
        appOverrideDao.deleteByAppKey(appKey)
    }

    suspend fun setAppHidden(app: AppInfo, hidden: Boolean) {
        val current = appOverrideDao.getByAppKey(app.appKey) ?: AppOverrideEntity(
            appKey = app.appKey,
            packageName = app.packageName,
            activityName = app.activityName
        )
        appOverrideDao.upsert(current.copy(isHidden = hidden))
    }

    suspend fun setAppLocked(app: AppInfo, locked: Boolean) {
        val current = appOverrideDao.getByAppKey(app.appKey) ?: AppOverrideEntity(
            appKey = app.appKey,
            packageName = app.packageName,
            activityName = app.activityName
        )
        appOverrideDao.upsert(current.copy(isLocked = locked))
    }

    suspend fun setAppDistracting(app: AppInfo, distracting: Boolean) {
        val current = appOverrideDao.getByAppKey(app.appKey) ?: AppOverrideEntity(
            appKey = app.appKey,
            packageName = app.packageName,
            activityName = app.activityName
        )
        appOverrideDao.upsert(current.copy(isDistracting = distracting))
    }

    suspend fun updateAppCategory(app: AppInfo, category: AppCategory) {
        val current = appOverrideDao.getByAppKey(app.appKey) ?: AppOverrideEntity(
            appKey = app.appKey,
            packageName = app.packageName,
            activityName = app.activityName
        )
        appOverrideDao.upsert(current.copy(categoryOverride = category.name))
    }

    suspend fun updateDrawerMode(mode: String) {
        launcherPreferences.setDrawerMode(mode)
    }

    fun launchApp(app: AppInfo): Boolean =
        launcherAppsManager.launchApp(app.packageName, app.activityName, app.userHandle)

    fun openAppInfo(packageName: String) = launcherAppsManager.openAppInfo(packageName)
    fun uninstallApp(packageName: String) = launcherAppsManager.uninstallApp(packageName)

    suspend fun refreshInstalledApps(): List<AppInfo> {
        launcherAppsManager.refreshApps()
        val apps = observeAllApps().first()
        val currentSettings = launcherPreferences.getSettings()
        iconCache.prewarmIcons(
            apps = apps.filterNot { it.isHidden },
            globalPackId = currentSettings.activeIconPackId,
            globalShape = currentSettings.iconShape,
            paddingScale = currentSettings.iconPaddingScale
        )
        return apps
    }
}
