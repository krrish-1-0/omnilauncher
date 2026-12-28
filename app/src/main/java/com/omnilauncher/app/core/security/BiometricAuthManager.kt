package com.omnilauncher.app.core.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.omnilauncher.app.core.platform.ActionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

enum class BiometricCapability {
    AVAILABLE,
    NO_HARDWARE,
    HW_UNAVAILABLE,
    NONE_ENROLLED,
    SECURITY_UPDATE_REQUIRED,
    UNKNOWN
}

/**
 * Biometric & device-credential authentication manager.
 * Always fails closed — never provides a silent unlock fallback when authentication
 * hardware or a [FragmentActivity] host is unavailable.
 */
@Singleton
class BiometricAuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }

    fun checkCapability(): BiometricCapability =
        when (BiometricManager.from(context).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricCapability.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricCapability.HW_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricCapability.SECURITY_UPDATE_REQUIRED
            else -> BiometricCapability.UNKNOWN
        }

    fun canAuthenticate(): Boolean = checkCapability() == BiometricCapability.AVAILABLE

    suspend fun authenticateResult(
        activity: FragmentActivity?,
        title: String = "Unlock Hidden Space",
        subtitle: String = "Verify your identity to continue"
    ): ActionResult<Unit> {
        if (activity == null) {
            return ActionResult.Unavailable("Authentication host is unavailable.")
        }
        return when (checkCapability()) {
            BiometricCapability.NO_HARDWARE ->
                ActionResult.UnsupportedDevice("No biometric or device-credential security is available.")
            BiometricCapability.NONE_ENROLLED ->
                ActionResult.NeedsPermission("DEVICE_CREDENTIAL", "Set up a screen lock or biometric credential in Android Settings first.")
            BiometricCapability.HW_UNAVAILABLE ->
                ActionResult.Unavailable("Biometric hardware is temporarily unavailable.")
            BiometricCapability.SECURITY_UPDATE_REQUIRED ->
                ActionResult.Unavailable("A system security update is required before authenticating.")
            BiometricCapability.UNKNOWN ->
                ActionResult.Failed("Unable to verify device authentication capability.")
            BiometricCapability.AVAILABLE -> suspendCancellableCoroutine { cont ->
                val prompt = startAuthenticate(
                    activity = activity,
                    title = title,
                    subtitle = subtitle,
                    onSuccess = { if (cont.isActive) cont.resume(ActionResult.Success(Unit)) },
                    onCancelled = { if (cont.isActive) cont.resume(ActionResult.Cancelled) },
                    onError = { msg -> if (cont.isActive) cont.resume(ActionResult.Failed(msg)) }
                )
                cont.invokeOnCancellation {
                    runCatching { prompt?.cancelAuthentication() }
                }
            }
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock Hidden Space",
        subtitle: String = "Verify your identity to continue",
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {},
        onCancelled: () -> Unit = {}
    ) {
        startAuthenticate(activity, title, subtitle, onSuccess, onError, onCancelled)
    }

    private fun startAuthenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ): BiometricPrompt? {
        if (activity.isFinishing || activity.isDestroyed) {
            onError("Authentication host is no longer active.")
            return null
        }
        val capability = checkCapability()
        if (capability != BiometricCapability.AVAILABLE) {
            val message = when (capability) {
                BiometricCapability.NONE_ENROLLED -> "Set up a screen lock or biometrics in Android Settings."
                BiometricCapability.NO_HARDWARE -> "Biometric or device credential authentication is not supported."
                BiometricCapability.HW_UNAVAILABLE -> "Biometric sensor is temporarily unavailable."
                else -> "Authentication is unavailable right now."
            }
            onError(message)
            return null
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onCancelled()
                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                        onError("Too many failed attempts. Unlock with your device credential or try again later.")
                    else -> onError(errString.toString())
                }
            }
        })

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(authenticators)
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }
        return runCatching {
            prompt.authenticate(builder.build())
            prompt
        }.getOrElse {
            onError(it.message ?: "Authentication error")
            null
        }
    }
}
