package com.omnilauncher.app.data.model

import android.os.Process
import android.os.UserHandle
import androidx.compose.runtime.Immutable

@Immutable
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val defaultLabel: String,
    val customLabel: String? = null,
    val category: AppCategory = AppCategory.UTILITIES,
    val phoneCategory: String = "Other Apps",
    val userHandle: UserHandle = Process.myUserHandle(),
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val isDistracting: Boolean = false,
    val customIconPath: String? = null,
    val iconPackPkg: String? = null,
    val iconPackDrawable: String? = null,
    val shapeOverride: String? = null,
    val scaleOverride: Float? = null,
    val swipeUpActionJson: String? = null,
    val unreadCount: Int = 0
) {
    val appKey: String
        get() = "$packageName/$activityName"

    val displayLabel: String
        get() = customLabel?.takeIf { it.isNotBlank() } ?: defaultLabel
}
