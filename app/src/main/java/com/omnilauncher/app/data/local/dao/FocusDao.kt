package com.omnilauncher.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import com.omnilauncher.app.data.local.entity.QuickTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions WHERE dayKey = :dayKey ORDER BY startedAtMs DESC")
    fun observeSessionsForDay(dayKey: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE status IN ('RUNNING', 'PAUSED') ORDER BY startedAtMs DESC LIMIT 1")
    fun observeActiveSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE status IN ('RUNNING', 'PAUSED') ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun getActiveSession(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllSessions(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM quick_tasks ORDER BY isCompleted ASC, sortOrder ASC, createdAtMs ASC")
    fun observeQuickTasks(): Flow<List<QuickTaskEntity>>

    @Query("SELECT * FROM quick_tasks ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getAllQuickTasks(): List<QuickTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: QuickTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<QuickTaskEntity>)

    @Query("DELETE FROM quick_tasks WHERE taskId = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("DELETE FROM quick_tasks")
    suspend fun clearAllTasks()
}
