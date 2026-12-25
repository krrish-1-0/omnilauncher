package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Persisted focus timer session backed by wall-clock timestamps so sessions survive
 * rotation, backgrounding, and process recreation without relying on an in-memory counter.
 */
@Serializable
@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["dayKey"]),
        Index(value = ["status"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey
    val sessionId: String,
    val startedAtMs: Long,
    val plannedDurationMs: Long,
    val elapsedMs: Long = 0L,
    val pausedAtMs: Long? = null,
    val endedAtMs: Long? = null,
    val status: String = STATUS_RUNNING,
    val dayKey: String
) {
    companion object {
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_PAUSED = "PAUSED"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}
