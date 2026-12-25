package com.omnilauncher.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeItemDao {
    @Query("SELECT * FROM home_items ORDER BY isDockItem ASC, pageIndex ASC, gridY ASC, gridX ASC, dockPosition ASC")
    fun observeAll(): Flow<List<HomeItemEntity>>

    @Query("SELECT * FROM home_items ORDER BY isDockItem ASC, pageIndex ASC, gridY ASC, gridX ASC, dockPosition ASC")
    suspend fun getAll(): List<HomeItemEntity>

    @Query("SELECT * FROM home_items WHERE isDockItem = 1 ORDER BY dockPosition ASC")
    fun observeDockItems(): Flow<List<HomeItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: HomeItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HomeItemEntity>)

    @Query("UPDATE home_items SET pageIndex = :pageIndex, gridX = :gridX, gridY = :gridY, isDockItem = 0, dockPosition = -1 WHERE itemId = :itemId")
    suspend fun moveToGrid(itemId: String, pageIndex: Int, gridX: Int, gridY: Int): Int

    @Query("UPDATE home_items SET isDockItem = 1, dockPosition = :dockPosition WHERE itemId = :itemId")
    suspend fun moveToDock(itemId: String, dockPosition: Int): Int

    @Query("DELETE FROM home_items WHERE itemId = :itemId")
    suspend fun deleteById(itemId: String)

    @Query("DELETE FROM home_items WHERE itemType = :itemType AND refId = :refId")
    suspend fun deleteByTypeAndRef(itemType: String, refId: String)

    @Query("DELETE FROM home_items WHERE appWidgetId = :appWidgetId")
    suspend fun deleteByWidgetId(appWidgetId: Int)

    @Query("DELETE FROM home_items")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<HomeItemEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertAll(items)
    }
}
