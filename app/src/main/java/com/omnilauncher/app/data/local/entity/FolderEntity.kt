package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val folderId: String,
    val title: String,
    val displayMode: String = DISPLAY_MODE_MODAL,
    val coverIconPath: String? = null,
    val gridCols: Int = 3,
    val backgroundStyle: String = "GLASS",
    val autoCategorize: Boolean = false,
    val pageIndex: Int = 0,
    val gridX: Int = 0,
    val gridY: Int = 0,
    // v2 Folder Icon Pack fields (defaulted for seamless migration & backup compatibility)
    val coverIconPreset: String? = null,
    val coverTintHex: String? = null,
    val coverIconStyle: String = "GLASS"
) {
    companion object {
        const val DISPLAY_MODE_MODAL = "MODAL"
        const val DISPLAY_MODE_LARGE_EXPANDABLE = "LARGE_EXPANDABLE"
        const val DISPLAY_MODE_COVER = "COVER"
    }
}
