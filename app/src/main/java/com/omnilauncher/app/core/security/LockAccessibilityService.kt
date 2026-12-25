package com.omnilauncher.app.core.security

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.omnilauncher.app.core.platform.ActionResult
import java.lang.ref.WeakReference

enum class LockServiceState {
    READY,
    ENABLED_CONNECTING,
    DISABLED,
    UNSUPPORTED_API
}

class LockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef?.get() === this) instanceRef = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<LockAccessibilityService>? = null

        fun getServiceState(context: Context): LockServiceState {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return LockServiceState.UNSUPPORTED_API
            if (!isServiceEnabled(context)) return LockServiceState.DISABLED
            return if (instanceRef?.get() != null) LockServiceState.READY else LockServiceState.ENABLED_CONNECTING
        }

        fun lockScreenResult(context: Context): ActionResult<Unit> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                return ActionResult.UnsupportedDevice("Double-tap screen lock requires Android 9 (API 28) or higher.")
            }
            if (!isServiceEnabled(context)) {
                return ActionResult.NeedsPermission(
                    permissionKey = "ACCESSIBILITY_LOCK",
                    message = "Enable OmniLauncher Screen Lock in Android Accessibility Settings to lock with double-tap."
                )
            }
            val service = instanceRef?.get()
                ?: return ActionResult.Unavailable("Accessibility service is connecting. Try again in a moment.")
            val ok = service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            return if (ok) {
                ActionResult.Success(Unit)
            } else {
                ActionResult.Failed("Android declined the screen-lock request.")
            }
        }

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return instanceRef?.get()?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
        }

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, LockAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }
            while (splitter.hasNext()) {
                if (ComponentName.unflattenFromString(splitter.next()) == expected) return true
            }
            return false
        }

        fun openAccessibilitySettings(context: Context): ActionResult<Unit> = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            ActionResult.Success(Unit)
        }.getOrElse { err ->
            ActionResult.Failed(err.message ?: "Unable to open Android Accessibility Settings.", err)
        }
    }
}
