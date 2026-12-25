package com.omnilauncher.app.data.repository

import com.omnilauncher.app.data.local.dao.FocusDao
import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import com.omnilauncher.app.data.local.entity.QuickTaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for persisted focus sessions and quick tasks.
 * All timer durations are derived from persisted timestamps so sessions survive
 * screen rotation, backgrounding, and process recreation without fabricated baselines.
 */
@Singleton
class FocusRepository @Inject constructor(
    private val focusDao: FocusDao
) {
    fun todayDayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun observeActiveSession(): Flow<FocusSessionEntity?> = focusDao.observeActiveSession()

    fun observeTodaySessions(dayKey: String = todayDayKey()): Flow<List<FocusSessionEntity>> =
        focusDao.observeSessionsForDay(dayKey)

    fun observeTodayFocusMinutes(dayKey: String = todayDayKey()): Flow<Int> =
        focusDao.observeSessionsForDay(dayKey).map { sessions ->
            computeTotalFocusMinutes(sessions)
        }

    fun observeQuickTasks(): Flow<List<QuickTaskEntity>> = focusDao.observeQuickTasks()

    suspend fun startSession(durationMinutes: Int, nowMs: Long = System.currentTimeMillis()): FocusSessionEntity {
        val existing = focusDao.getActiveSession()
        if (existing != null && existing.status == FocusSessionEntity.STATUS_RUNNING) {
            return existing
        }
        val durationMs = durationMinutes.coerceIn(1, 180) * 60_000L
        val session = FocusSessionEntity(
            sessionId = UUID.randomUUID().toString(),
            startedAtMs = nowMs,
            plannedDurationMs = durationMs,
            elapsedMs = 0L,
            pausedAtMs = null,
            endedAtMs = null,
            status = FocusSessionEntity.STATUS_RUNNING,
            dayKey = todayDayKey(nowMs)
        )
        focusDao.upsertSession(session)
        return session
    }

    suspend fun pauseActiveSession(nowMs: Long = System.currentTimeMillis()): FocusSessionEntity? {
        val active = focusDao.getActiveSession() ?: return null
        if (active.status != FocusSessionEntity.STATUS_RUNNING) return active
        val elapsed = computeElapsedMs(active, nowMs)
        val paused = active.copy(
            elapsedMs = elapsed,
            pausedAtMs = nowMs,
            status = FocusSessionEntity.STATUS_PAUSED
        )
        focusDao.upsertSession(paused)
        return paused
    }

    suspend fun resumeActiveSession(nowMs: Long = System.currentTimeMillis()): FocusSessionEntity? {
        val active = focusDao.getActiveSession() ?: return null
        if (active.status != FocusSessionEntity.STATUS_PAUSED) return active
        val resumed = active.copy(
            startedAtMs = nowMs,
            pausedAtMs = null,
            status = FocusSessionEntity.STATUS_RUNNING
        )
        focusDao.upsertSession(resumed)
        return resumed
    }

    suspend fun completeActiveSession(nowMs: Long = System.currentTimeMillis()): FocusSessionEntity? {
        val active = focusDao.getActiveSession() ?: return null
        val elapsed = computeElapsedMs(active, nowMs)
        val completed = active.copy(
            elapsedMs = elapsed,
            pausedAtMs = null,
            endedAtMs = nowMs,
            status = FocusSessionEntity.STATUS_COMPLETED
        )
        focusDao.upsertSession(completed)
        return completed
    }

    suspend fun resetActiveSession(nowMs: Long = System.currentTimeMillis()) {
        val active = focusDao.getActiveSession() ?: return
        val cancelled = active.copy(
            endedAtMs = nowMs,
            status = FocusSessionEntity.STATUS_CANCELLED
        )
        focusDao.upsertSession(cancelled)
    }

    suspend fun addTask(title: String, nowMs: Long = System.currentTimeMillis()): QuickTaskEntity? {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return null
        val existing = focusDao.getAllQuickTasks()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val task = QuickTaskEntity(
            taskId = UUID.randomUUID().toString(),
            title = trimmed,
            isCompleted = false,
            sortOrder = nextOrder,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
        focusDao.upsertTask(task)
        return task
    }

    suspend fun toggleTask(task: QuickTaskEntity, nowMs: Long = System.currentTimeMillis()) {
        focusDao.upsertTask(task.copy(isCompleted = !task.isCompleted, updatedAtMs = nowMs))
    }

    suspend fun updateTaskTitle(task: QuickTaskEntity, newTitle: String, nowMs: Long = System.currentTimeMillis()) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        focusDao.upsertTask(task.copy(title = trimmed, updatedAtMs = nowMs))
    }

    suspend fun deleteTask(taskId: String) {
        focusDao.deleteTask(taskId)
    }

    suspend fun restoreTask(task: QuickTaskEntity) {
        focusDao.upsertTask(task)
    }

    suspend fun reorderTasks(orderedTasks: List<QuickTaskEntity>, nowMs: Long = System.currentTimeMillis()) {
        val updated = orderedTasks.mapIndexed { idx, task ->
            task.copy(sortOrder = idx, updatedAtMs = nowMs)
        }
        focusDao.upsertTasks(updated)
    }

    companion object {
        fun computeElapsedMs(session: FocusSessionEntity, nowMs: Long = System.currentTimeMillis()): Long {
            return when (session.status) {
                FocusSessionEntity.STATUS_RUNNING -> {
                    val delta = (nowMs - session.startedAtMs).coerceAtLeast(0L)
                    (session.elapsedMs + delta).coerceAtMost(session.plannedDurationMs)
                }
                FocusSessionEntity.STATUS_PAUSED,
                FocusSessionEntity.STATUS_COMPLETED -> session.elapsedMs.coerceAtLeast(0L)
                else -> 0L
            }
        }

        fun computeRemainingSeconds(session: FocusSessionEntity, nowMs: Long = System.currentTimeMillis()): Int {
            val elapsed = computeElapsedMs(session, nowMs)
            val remainingMs = (session.plannedDurationMs - elapsed).coerceAtLeast(0L)
            return ((remainingMs + 999L) / 1000L).toInt()
        }

        fun computeTotalFocusMinutes(sessions: List<FocusSessionEntity>): Int {
            val totalMs = sessions
                .filter { it.status == FocusSessionEntity.STATUS_COMPLETED }
                .sumOf { it.elapsedMs.coerceAtLeast(0L) }
            return (totalMs / 60_000L).toInt()
        }
    }
}
