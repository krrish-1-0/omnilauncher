package com.omnilauncher.app.core.platform

/**
 * Typed outcome for user-triggered device, permission, security, and persistence actions.
 * Replaces silent boolean/swallowed `runCatching` failures so the UI can show accurate feedback.
 */
sealed interface ActionResult<out T> {
    data class Success<T>(val value: T) : ActionResult<T>
    data class NeedsPermission(val permissionKey: String, val message: String) : ActionResult<Nothing>
    data class UnsupportedDevice(val reason: String) : ActionResult<Nothing>
    data class Unavailable(val reason: String) : ActionResult<Nothing>
    data object Cancelled : ActionResult<Nothing>
    data class Failed(val reason: String, val cause: Throwable? = null) : ActionResult<Nothing>
}
