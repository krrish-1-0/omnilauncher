package com.omnilauncher.app.data.repository

import com.omnilauncher.app.data.local.dao.HomeItemDao
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherSettings
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeRepository @Inject constructor(
    private val homeItemDao: HomeItemDao,
    private val launcherPreferences: LauncherPreferences
) {
    fun observeHomeItems(): Flow<List<HomeItemEntity>> = homeItemDao.observeAll()
    fun observeDockItems(): Flow<List<HomeItemEntity>> = homeItemDao.observeDockItems()
    fun observeSettings(): Flow<LauncherSettings> = launcherPreferences.settings

    suspend fun seedInitialLayoutIfEmpty(defaultAppKeys: List<String>) {
        if (homeItemDao.getAll().isNotEmpty() || defaultAppKeys.isEmpty()) return
        val dockApps = defaultAppKeys.take(5).mapIndexed { index, key ->
            HomeItemEntity(
                itemId = "dock_$index",
                itemType = HomeItemEntity.TYPE_APP,
                refId = key,
                pageIndex = 0,
                gridX = index,
                gridY = 0,
                isDockItem = true,
                dockPosition = index
            )
        }
        val page0Apps = defaultAppKeys.drop(5).take(10).mapIndexed { idx, key ->
            HomeItemEntity(
                itemId = "home_p0_$idx",
                itemType = HomeItemEntity.TYPE_APP,
                refId = key,
                pageIndex = 0,
                gridX = idx % 5,
                gridY = idx / 5,
                isDockItem = false
            )
        }
        val page1Apps = defaultAppKeys.drop(15).take(8).mapIndexed { idx, key ->
            HomeItemEntity(
                itemId = "home_p1_$idx",
                itemType = HomeItemEntity.TYPE_APP,
                refId = key,
                pageIndex = 1,
                gridX = idx % 5,
                gridY = idx / 5,
                isDockItem = false
            )
        }
        homeItemDao.upsertAll(dockApps + page0Apps + page1Apps)
    }

    suspend fun seedInitialHomeIfEmpty(apps: List<AppInfo>) {
        seedInitialLayoutIfEmpty(apps.map { it.appKey })
    }

    suspend fun addHomeItem(item: HomeItemEntity) = homeItemDao.upsert(item)

    suspend fun addSingleAppToHomePage(appKey: String, pageIndex: Int, cols: Int = 5) {
        val safeCols = HomeGridPolicy.clampColumns(cols)
        val all = homeItemDao.getAll()
        val existingOnPage = all.filter {
            !it.isDockItem && it.itemType != HomeItemEntity.TYPE_WIDGET_STACK && it.pageIndex == pageIndex
        }
        if (existingOnPage.any { it.itemType == HomeItemEntity.TYPE_APP && it.refId == appKey }) return
        val idx = existingOnPage.size
        homeItemDao.upsert(
            HomeItemEntity(
                itemId = "home_${UUID.randomUUID()}",
                itemType = HomeItemEntity.TYPE_APP,
                refId = appKey,
                pageIndex = pageIndex,
                gridX = idx % safeCols,
                gridY = idx / safeCols,
                isDockItem = false
            )
        )
    }

    suspend fun syncAppsOnHomePage(selectedAppKeys: List<String>, pageIndex: Int, cols: Int = 5) {
        val safeCols = HomeGridPolicy.clampColumns(cols)
        val all = homeItemDao.getAll()
        val pageItems = all.filter {
            !it.isDockItem && it.itemType != HomeItemEntity.TYPE_WIDGET_STACK && it.pageIndex == pageIndex
        }
        val selectedSet = selectedAppKeys.toSet()

        // Remove unselected app items from this page (preserve folders!)
        pageItems.filter { it.itemType == HomeItemEntity.TYPE_APP && it.refId !in selectedSet }
            .forEach { homeItemDao.deleteById(it.itemId) }

        val remainingKeys = pageItems
            .filter { it.itemType == HomeItemEntity.TYPE_APP && it.refId in selectedSet }
            .map { it.refId }
            .toSet()

        val foldersCount = pageItems.count { it.itemType == HomeItemEntity.TYPE_FOLDER }
        var nextIdx = foldersCount + remainingKeys.size

        selectedAppKeys.filter { it !in remainingKeys }.forEach { key ->
            homeItemDao.upsert(
                HomeItemEntity(
                    itemId = "home_${UUID.randomUUID()}",
                    itemType = HomeItemEntity.TYPE_APP,
                    refId = key,
                    pageIndex = pageIndex,
                    gridX = nextIdx % safeCols,
                    gridY = nextIdx / safeCols,
                    isDockItem = false
                )
            )
            nextIdx += 1
        }
    }

    suspend fun moveItemToPage(itemId: String, targetPage: Int, cols: Int = 5) {
        val safeCols = HomeGridPolicy.clampColumns(cols)
        val safePage = targetPage.coerceIn(0, HomeGridPolicy.MAX_PAGES - 1)
        val targetItems = homeItemDao.getAll().filter {
            !it.isDockItem && it.itemType != HomeItemEntity.TYPE_WIDGET_STACK && it.pageIndex == safePage && it.itemId != itemId
        }
        val idx = targetItems.size
        homeItemDao.moveToGrid(itemId, safePage, idx % safeCols, idx / safeCols)
    }

    suspend fun togglePinToDock(appKey: String, maxDockIcons: Int = 5) {
        val dock = homeItemDao.getAll().filter { it.isDockItem }.sortedBy { it.dockPosition }
        val existing = dock.firstOrNull { it.refId == appKey }
        if (existing != null) {
            removeAppFromDock(appKey)
            return
        }
        val limit = HomeGridPolicy.clampDockSlots(maxDockIcons)
        if (dock.size >= limit) {
            // Replace the last dock slot cleanly
            val last = dock.last()
            homeItemDao.upsert(last.copy(refId = appKey))
        } else {
            addAppToDock(appKey, maxDockIcons)
        }
    }

    suspend fun addAppToDock(appKey: String, maxDockIcons: Int = 5): Boolean {
        val dock = homeItemDao.getAll().filter { it.isDockItem }.sortedBy { it.dockPosition }
        if (dock.any { it.refId == appKey }) return false
        val limit = HomeGridPolicy.clampDockSlots(maxDockIcons)
        if (dock.size >= limit) return false
        val nextPos = dock.size
        homeItemDao.upsert(
            HomeItemEntity(
                itemId = "dock_${UUID.randomUUID()}",
                itemType = HomeItemEntity.TYPE_APP,
                refId = appKey,
                pageIndex = 0,
                gridX = nextPos,
                gridY = 0,
                isDockItem = true,
                dockPosition = nextPos
            )
        )
        return true
    }

    suspend fun removeAppFromDock(appKey: String) {
        val dock = homeItemDao.getAll().filter { it.isDockItem }.sortedBy { it.dockPosition }
        val target = dock.firstOrNull { it.refId == appKey } ?: return
        homeItemDao.deleteById(target.itemId)
        val remaining = dock.filter { it.itemId != target.itemId }
        remaining.forEachIndexed { idx, item ->
            if (item.dockPosition != idx || item.gridX != idx) {
                homeItemDao.upsert(item.copy(dockPosition = idx, gridX = idx))
            }
        }
    }

    suspend fun replaceDockApp(oldAppKey: String, newAppKey: String) {
        if (oldAppKey == newAppKey) return
        val dock = homeItemDao.getAll().filter { it.isDockItem }.sortedBy { it.dockPosition }
        if (dock.any { it.refId == newAppKey }) return
        val target = dock.firstOrNull { it.refId == oldAppKey } ?: return
        homeItemDao.upsert(target.copy(refId = newAppKey))
    }

    suspend fun moveDockApp(appKey: String, delta: Int) {
        val dock = homeItemDao.getAll().filter { it.isDockItem }.sortedBy { it.dockPosition }.toMutableList()
        val fromIdx = dock.indexOfFirst { it.refId == appKey }
        if (fromIdx == -1) return
        val toIdx = (fromIdx + delta).coerceIn(0, dock.lastIndex)
        if (toIdx == fromIdx) return
        val moved = dock.removeAt(fromIdx)
        dock.add(toIdx, moved)
        dock.forEachIndexed { idx, item ->
            if (item.dockPosition != idx || item.gridX != idx) {
                homeItemDao.upsert(item.copy(dockPosition = idx, gridX = idx))
            }
        }
    }

    suspend fun addWidgetStackItem(appWidgetId: Int) {
        homeItemDao.upsert(
            HomeItemEntity(
                itemId = "widget_$appWidgetId",
                itemType = HomeItemEntity.TYPE_WIDGET_STACK,
                refId = appWidgetId.toString(),
                appWidgetId = appWidgetId
            )
        )
    }

    suspend fun addFolderToHome(folderId: String, pageIndex: Int, gridX: Int, gridY: Int, spanX: Int = 1, spanY: Int = 1) {
        homeItemDao.upsert(
            HomeItemEntity(
                itemId = "folder_$folderId",
                itemType = HomeItemEntity.TYPE_FOLDER,
                refId = folderId,
                pageIndex = pageIndex,
                gridX = gridX,
                gridY = gridY,
                spanX = spanX,
                spanY = spanY
            )
        )
    }

    suspend fun placeFolderOnGrid(folderId: String, pageIndex: Int = 0, gridX: Int = 0, gridY: Int = 0) {
        addFolderToHome(folderId = folderId, pageIndex = pageIndex, gridX = gridX, gridY = gridY)
    }

    suspend fun moveItem(itemId: String, pageIndex: Int, gridX: Int, gridY: Int) {
        homeItemDao.moveToGrid(itemId, pageIndex, gridX, gridY)
    }

    suspend fun removeWidgetStackItem(appWidgetId: Int) {
        homeItemDao.deleteById("widget_$appWidgetId")
    }

    suspend fun removeItem(itemId: String) = homeItemDao.deleteById(itemId)

    suspend fun removeItemByRef(refId: String) {
        homeItemDao.getAll().filter { it.refId == refId }.forEach { homeItemDao.deleteById(it.itemId) }
    }

    suspend fun updateSettings(settings: LauncherSettings) = launcherPreferences.applySettings(settings)

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) = launcherPreferences.updateSettings(transform)

    suspend fun applySettings(settings: LauncherSettings) = launcherPreferences.applySettings(settings)

    suspend fun setPageLayoutMode(pageIndex: Int, mode: String) = launcherPreferences.setPageLayoutMode(pageIndex, mode)

    suspend fun setShowHomeAddButton(show: Boolean) = launcherPreferences.setShowHomeAddButton(show)

    suspend fun getHabitAiJson(): String = launcherPreferences.getSettings().habitAiJson

    suspend fun saveHabitAiJson(raw: String) = launcherPreferences.setHabitAiJson(raw)

    suspend fun migrateLegacyFavoritesIfNeeded() = launcherPreferences.migrateLegacyFavoritesIfNeeded()
}
