package com.omnilauncher.app.data.repository

import com.omnilauncher.app.data.local.dao.FolderDao
import com.omnilauncher.app.data.local.entity.FolderAppCrossRef
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FolderRepository @Inject constructor(
    private val folderDao: FolderDao
) {
    fun observeFoldersWithApps(): Flow<List<FolderWithApps>> = combine(
        folderDao.observeAllFolders(),
        folderDao.observeAllCrossRefs()
    ) { folders, crossRefs ->
        val grouped = crossRefs.groupBy { it.folderId }
        folders.map { folder ->
            val keys = grouped[folder.folderId]
                ?.sortedBy { it.sortOrder }
                ?.map { it.appKey }
                .orEmpty()
            FolderWithApps(folder = folder, appKeys = keys)
        }
    }

    suspend fun createFolder(
        title: String,
        appKeys: List<String> = emptyList(),
        displayMode: String = FolderEntity.DISPLAY_MODE_MODAL,
        pageIndex: Int = 0,
        gridX: Int = 0,
        gridY: Int = 0,
        coverIconPreset: String? = null,
        coverTintHex: String? = null,
        coverIconStyle: String = "GLASS"
    ): FolderEntity {
        val folder = FolderEntity(
            folderId = UUID.randomUUID().toString(),
            title = title.ifBlank { "Folder" },
            displayMode = displayMode,
            pageIndex = pageIndex,
            gridX = gridX,
            gridY = gridY,
            coverIconPreset = coverIconPreset,
            coverTintHex = coverTintHex,
            coverIconStyle = coverIconStyle
        )
        folderDao.upsertFolder(folder)
        if (appKeys.isNotEmpty()) {
            folderDao.replaceAppsInFolder(folder.folderId, appKeys)
        }
        return folder
    }

    /**
     * One-tap Smart Auto-Folders: groups ALL installed apps into 6 curated folders
     * (Social, Work, Media, Games, Finance, Utilities) with matching Folder Icon Pack presets
     * and places them cleanly onto the Home Screen.
     */
    suspend fun createAutoFoldersForAllApps(
        apps: List<AppInfo>,
        homeRepository: HomeRepository
    ): List<FolderEntity> {
        if (apps.isEmpty()) return emptyList()

        data class AutoBucket(
            val id: String,
            val title: String,
            val preset: String,
            val tintHex: String,
            val style: String,
            val category: AppCategory
        )

        val buckets = listOf(
            AutoBucket("auto_folder_social", "Social", "SOCIAL", "#38BDF8", "GLASS", AppCategory.SOCIAL),
            AutoBucket("auto_folder_work", "Work", "WORK", "#818CF8", "NEON_OUTLINE", AppCategory.WORK),
            AutoBucket("auto_folder_media", "Media", "MEDIA", "#F43F5E", "SOLID_GRADIENT", AppCategory.MEDIA),
            AutoBucket("auto_folder_games", "Games", "GAMES", "#A855F7", "NEON_OUTLINE", AppCategory.GAMES),
            AutoBucket("auto_folder_finance", "Finance", "FINANCE", "#10B981", "SOLID_GRADIENT", AppCategory.FINANCE),
            AutoBucket("auto_folder_utilities", "Utilities", "UTILITIES", "#94A3B8", "MINIMAL", AppCategory.UTILITIES)
        )

        val grouped = apps.groupBy { app ->
            when (app.category) {
                AppCategory.SOCIAL -> AppCategory.SOCIAL
                AppCategory.WORK -> AppCategory.WORK
                AppCategory.MEDIA -> AppCategory.MEDIA
                AppCategory.GAMES -> AppCategory.GAMES
                AppCategory.FINANCE -> AppCategory.FINANCE
                else -> AppCategory.UTILITIES
            }
        }

        val created = mutableListOf<FolderEntity>()
        buckets.forEachIndexed { idx, bucket ->
            val bucketApps = grouped[bucket.category].orEmpty().map { it.appKey }
            if (bucketApps.isEmpty()) return@forEachIndexed

            val gx = idx % 3
            val gy = idx / 3
            val entity = FolderEntity(
                folderId = bucket.id,
                title = bucket.title,
                displayMode = FolderEntity.DISPLAY_MODE_MODAL,
                gridCols = 3,
                backgroundStyle = "GLASS",
                autoCategorize = true,
                pageIndex = 0,
                gridX = gx,
                gridY = gy,
                coverIconPreset = bucket.preset,
                coverTintHex = bucket.tintHex,
                coverIconStyle = bucket.style
            )
            folderDao.upsertFolder(entity)
            folderDao.replaceAppsInFolder(entity.folderId, bucketApps)
            homeRepository.placeFolderOnGrid(
                folderId = entity.folderId,
                pageIndex = 0,
                gridX = gx,
                gridY = gy
            )
            created.add(entity)
        }
        return created
    }

    suspend fun updateFolder(folder: FolderEntity) {
        folderDao.upsertFolder(folder)
    }

    suspend fun setFolderApps(folderId: String, orderedAppKeys: List<String>) {
        folderDao.replaceAppsInFolder(folderId, orderedAppKeys)
    }

    suspend fun addAppToFolder(folderId: String, appKey: String) {
        val existing = folderDao.getAppKeysForFolder(folderId)
        if (appKey !in existing) {
            folderDao.upsertCrossRef(
                FolderAppCrossRef(
                    folderId = folderId,
                    appKey = appKey,
                    sortOrder = existing.size
                )
            )
        }
    }

    suspend fun removeAppFromFolder(folderId: String, appKey: String) {
        folderDao.deleteCrossRef(folderId, appKey)
    }

    suspend fun deleteFolder(folderId: String) {
        folderDao.deleteFolderAndApps(folderId)
    }
}
