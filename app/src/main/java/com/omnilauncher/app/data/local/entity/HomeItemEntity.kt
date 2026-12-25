package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "home_items")
data class HomeItemEntity(
    @PrimaryKey val itemId: String,
    val itemType: String,
    val refId: String,
    val pageIndex: Int = 0,
    val gridX: Int = 0,
    val gridY: Int = 0,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val appWidgetId: Int = -1,
    val isDockItem: Boolean = false,
    val dockPosition: Int = -1
) {
    companion object {
        const val TYPE_APP = "APP"
        const val TYPE_FOLDER = "FOLDER"
        const val TYPE_WIDGET = "WIDGET"
        const val TYPE_WIDGET_STACK = "WIDGET_STACK"
    }
}
