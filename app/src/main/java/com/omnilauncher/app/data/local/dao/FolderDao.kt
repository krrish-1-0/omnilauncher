package com.omnilauncher.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.omnilauncher.app.data.local.entity.FolderAppCrossRef
import com.omnilauncher.app.data.local.entity.FolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY pageIndex ASC, gridY ASC, gridX ASC, title ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY pageIndex ASC, gridY ASC, gridX ASC, title ASC")
    suspend fun getAllFolders(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE folderId = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: String): FolderEntity?

    @Query("SELECT * FROM folder_app_cross_ref ORDER BY folderId ASC, sortOrder ASC")
    fun observeAllCrossRefs(): Flow<List<FolderAppCrossRef>>

    @Query("SELECT * FROM folder_app_cross_ref ORDER BY folderId ASC, sortOrder ASC")
    suspend fun getAllCrossRefs(): List<FolderAppCrossRef>

    @Query("SELECT appKey FROM folder_app_cross_ref WHERE folderId = :folderId ORDER BY sortOrder ASC")
    suspend fun getAppKeysForFolder(folderId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<FolderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRef(crossRef: FolderAppCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRefs(crossRefs: List<FolderAppCrossRef>)

    @Query("DELETE FROM folder_app_cross_ref WHERE folderId = :folderId AND appKey = :appKey")
    suspend fun deleteCrossRef(folderId: String, appKey: String)

    @Query("DELETE FROM folder_app_cross_ref WHERE folderId = :folderId")
    suspend fun clearAppsInFolder(folderId: String)

    @Query("DELETE FROM folders WHERE folderId = :folderId")
    suspend fun deleteFolderById(folderId: String)

    @Query("DELETE FROM folder_app_cross_ref")
    suspend fun clearAllCrossRefs()

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()

    @Transaction
    suspend fun replaceAppsInFolder(folderId: String, orderedAppKeys: List<String>) {
        clearAppsInFolder(folderId)
        val refs = orderedAppKeys.distinct().mapIndexed { index, appKey ->
            FolderAppCrossRef(folderId = folderId, appKey = appKey, sortOrder = index)
        }
        if (refs.isNotEmpty()) upsertCrossRefs(refs)
    }

    @Transaction
    suspend fun deleteFolderAndApps(folderId: String) {
        clearAppsInFolder(folderId)
        deleteFolderById(folderId)
    }
}
