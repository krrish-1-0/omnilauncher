package com.omnilauncher.app.core.permissions

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.omnilauncher.app.core.notifications.OmniNotificationListener
import com.omnilauncher.app.core.security.LockAccessibilityService
import com.omnilauncher.app.core.usage.AppUsageTracker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class PermissionSnapshot(
    val notificationListenerEnabled: Boolean = false,
    val accessibilityServiceEnabled: Boolean = false,
    val usageAccessEnabled: Boolean = false,
    val contactsGranted: Boolean = false,
    val calendarGranted: Boolean = false,
    val locationGranted: Boolean = false
)

/**
 * Single source of truth for runtime and special Android permissions used by OmniLauncher.
 * Always call [refresh] on Activity ON_RESUME so changes made in Android Settings reflect immediately.
 */
@Singleton
class PermissionStatusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appUsageTracker: AppUsageTracker
) {
    private val _status = MutableStateFlow(PermissionSnapshot())
    val status: StateFlow<PermissionSnapshot> = _status.asStateFlow()

    init {
        refresh()
    }

    fun refresh(): PermissionSnapshot {
        val snapshot = PermissionSnapshot(
            notificationListenerEnabled = isNotificationListenerEnabled(),
            accessibilityServiceEnabled = LockAccessibilityService.isServiceEnabled(context),
            usageAccessEnabled = appUsageTracker.hasUsageAccess(),
            contactsGranted = hasPermission(Manifest.permission.READ_CONTACTS),
            calendarGranted = hasPermission(Manifest.permission.READ_CALENDAR),
            locationGranted = hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        )
        _status.value = snapshot
        return snapshot
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, OmniNotificationListener::class.java)
        return flat.split(':').any { token ->
            val parsed = ComponentName.unflattenFromString(token)
            parsed == expected
        }
    }
}
