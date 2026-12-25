package com.omnilauncher.app.ui.settings

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.security.BiometricAuthManager
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.ui.design.*
import kotlinx.coroutines.delay

/**
 * Security-hardened Hidden Space screen (Spec Section 5.8).
 * - Always requires biometric / device-credential authentication at the boundary.
 * - Zero non-FragmentActivity auto-unlock fallback (fails closed).
 * - Hides hidden-app count and package names until authenticated.
 * - Relocks automatically on ON_PAUSE / ON_STOP and after 2-minute inactivity timeout.
 * - Sets FLAG_SECURE while open to prevent Recents thumbnail leakage.
 * - Clearly discloses that hiding is launcher-only (apps remain installed in Android Settings).
 */
@Composable
fun HiddenSpaceScreen(
    hiddenApps: List<AppInfo>,
    biometricAuthManager: BiometricAuthManager,
    onLaunchApp: (AppInfo) -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onBack: () -> Unit,
    alreadyAuthenticated: Boolean = false, // Ignored at security boundary for safety
    iconCache: IconCache? = null
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val colors = LocalOmniColors.current

    var unlocked by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Prevent screenshots and Recents preview snapshots while Hidden Space is open
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            unlocked = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Relock immediately whenever the app backgrounds or loses foreground focus
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        unlocked = false
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        unlocked = false
    }

    // Automatic inactivity relock timeout (2 minutes)
    LaunchedEffect(unlocked, lastInteractionMs) {
        if (!unlocked) return@LaunchedEffect
        delay(120_000L)
        unlocked = false
    }

    fun triggerAuth() {
        authError = null
        if (activity == null) {
            // Fail closed: never unlock when FragmentActivity host is missing
            unlocked = false
            authError = "Authentication host unavailable. Return to the launcher and try again."
            return
        }
        biometricAuthManager.authenticate(
            activity = activity,
            title = "Unlock Hidden Space",
            subtitle = "Verify with biometrics or device PIN/pattern",
            onSuccess = {
                unlocked = true
                authError = null
                lastInteractionMs = System.currentTimeMillis()
            },
            onCancelled = {
                unlocked = false
                authError = "Authentication cancelled."
            },
            onError = { msg ->
                unlocked = false
                authError = msg
            }
        )
    }

    LaunchedEffect(Unit) {
        triggerAuth()
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Hidden Space",
                subtitle = if (unlocked) "${hiddenApps.size} hidden in OmniLauncher" else "Locked",
                onBack = {
                    unlocked = false
                    onBack()
                },
                actions = {
                    if (unlocked) {
                        IconButton(
                            onClick = { unlocked = false },
                            modifier = Modifier.size(OmniSpacing.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lock Hidden Space",
                                tint = colors.textPrimary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = OmniSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            if (!unlocked) {
                Spacer(Modifier.height(OmniSpacing.xl))
                OmniEmptyState(
                    icon = Icons.Rounded.Lock,
                    title = "Hidden Space is Locked",
                    message = "Authenticate with biometrics or your device PIN to view apps hidden from OmniLauncher.",
                    actionLabel = "Unlock",
                    onAction = ::triggerAuth
                )
                authError?.let { err ->
                    OmniErrorBanner(
                        message = err,
                        retryLabel = "Retry",
                        onRetry = ::triggerAuth
                    )
                }
            } else {
                OmniCard(variant = OmniCardVariant.Outlined) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.info,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Launcher-only hiding: apps hidden here stay installed and remain visible in Android Settings and other launchers.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                if (hiddenApps.isEmpty()) {
                    OmniEmptyState(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "No hidden apps",
                        message = "Long-press any app in OmniLauncher and choose Hide to move it here."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(OmniSpacing.xs),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        items(hiddenApps, key = { it.appKey }) { app ->
                            OmniCard(
                                variant = OmniCardVariant.Flat,
                                contentPadding = PaddingValues(horizontal = OmniSpacing.sm, vertical = OmniSpacing.xs),
                                onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    onLaunchApp(app)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = OmniSpacing.minRowHeight),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
                                ) {
                                    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = app.appKey) {
                                        value = iconCache?.getIcon(app)
                                    }
                                    val loadedBmp = bmp
                                    if (loadedBmp != null) {
                                        Image(
                                            bitmap = loadedBmp,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Apps,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.displayLabel,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            color = colors.textTertiary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            lastInteractionMs = System.currentTimeMillis()
                                            onUnhideApp(app)
                                        },
                                        modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                                    ) {
                                        Text("Unhide")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
