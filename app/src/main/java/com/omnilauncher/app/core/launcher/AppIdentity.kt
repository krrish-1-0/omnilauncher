package com.omnilauncher.app.core.launcher

/**
 * Canonical, profile-aware identity for installed launcher activities.
 *
 * Primary-profile apps keep the legacy `packageName/activityName` format so all existing Room
 * records (`app_overrides`, `home_items`, `folder_app_cross_ref`), habit stats, and backup files
 * remain 100% backward-compatible without destructive migration.
 *
 * Secondary profiles (Work Profile, Private Space, etc.) append `#u<userSerialNumber>` so identical
 * package/activity pairs across profiles never collide in caches, overrides, folders, or UI keys.
 */
object AppIdentity {
    const val PRIMARY_USER_SERIAL = 0L
    private const val PROFILE_SEPARATOR = "#u"

    fun key(
        packageName: String,
        activityName: String,
        userSerialNumber: Long = PRIMARY_USER_SERIAL,
        isPrimaryProfile: Boolean = (userSerialNumber == PRIMARY_USER_SERIAL)
    ): String {
        val base = "$packageName/$activityName"
        return if (isPrimaryProfile) {
            base
        } else {
            "$base$PROFILE_SEPARATOR$userSerialNumber"
        }
    }

    fun isSecondaryProfileKey(appKey: String): Boolean = appKey.contains(PROFILE_SEPARATOR)

    fun extractUserSerial(appKey: String): Long? {
        val idx = appKey.lastIndexOf(PROFILE_SEPARATOR)
        if (idx < 0) return null
        return appKey.substring(idx + PROFILE_SEPARATOR.length).toLongOrNull()
    }

    fun stripProfileSuffix(appKey: String): String {
        val idx = appKey.lastIndexOf(PROFILE_SEPARATOR)
        return if (idx >= 0) appKey.substring(0, idx) else appKey
    }
}
