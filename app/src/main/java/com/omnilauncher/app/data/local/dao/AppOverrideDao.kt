package com.omnilauncher.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.omnilauncher.app.data.local.entity.AppOverrideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppOverrideDao {
    @Query("SELECT * FROM app_overrides")
    fun observeAll(): Flow<List<AppOverrideEntity>>

    @Query("SELECT * FROM app_overrides")
    suspend fun getAll(): List<AppOverrideEntity>

    @Query("SELECT * FROM app_overrides WHERE appKey = :appKey LIMIT 1")
    suspend fun getByAppKey(appKey: String): AppOverrideEntity?

    @Query("SELECT * FROM app_overrides WHERE isHidden = 1")
    fun observeHidden(): Flow<List<AppOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AppOverrideEntity>)

    @Query("DELETE FROM app_overrides WHERE appKey = :appKey")
    suspend fun deleteByAppKey(appKey: String)

    @Query("DELETE FROM app_overrides WHERE packageName = :packageName")
    suspend fun deleteByPackageName(packageName: String)

    @Query("DELETE FROM app_overrides")
    suspend fun clearAll()
}
