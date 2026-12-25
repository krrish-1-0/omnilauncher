package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "folder_app_cross_ref",
    primaryKeys = ["folderId", "appKey"],
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["folderId"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["appKey"])
    ]
)
data class FolderAppCrossRef(
    val folderId: String,
    val appKey: String,
    val sortOrder: Int = 0
)
