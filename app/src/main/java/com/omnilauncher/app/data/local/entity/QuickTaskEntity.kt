package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Persisted quick task item for the Focus Hub, supporting edit, completion, delete, and reorder.
 */
@Serializable
@Entity(tableName = "quick_tasks")
data class QuickTaskEntity(
    @PrimaryKey
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)
