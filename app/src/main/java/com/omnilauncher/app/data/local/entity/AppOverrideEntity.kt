package com.omnilauncher.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "app_overrides")
data class AppOverrideEntity(
    @PrimaryKey val appKey: String,
    val packageName: String,
    val activityName: String,
    val customLabel: String? = null,
    val customIconPath: String? = null,
    val iconPackPkg: String? = null,
    val iconPackDrawable: String? = null,
    val shapeOverride: String? = null,
    val scaleOverride: Float? = null,
    val swipeUpActionJson: String? = null,
    val categoryOverride: String? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val isDistracting: Boolean = false
)
